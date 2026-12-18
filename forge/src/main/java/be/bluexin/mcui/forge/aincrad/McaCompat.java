package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.themes.miniscript.SocialSource.Row;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ponte opcional com o Minecraft Comes Alive (MCA), sem depender do jar: mostra o casamento (estado e cônjuge)
 * e abre as telas do MCA pelo menu SAO: árvore da família, chamar a família, a aldeia e a busca de aldeões.
 * O MCA usa o pacote "forge.net.mca" no Forge. Se mudar, a ponte se desliga.
 */
public final class McaCompat {
    private static final String P = "forge.net.mca.";
    private static long lastRequest;

    private McaCompat() {}

    public static boolean present() {
        return ModList.get().isLoaded("mca");
    }

    private static Runnable open(String screen, Object... args) {
        return () -> {
            try {
                Class<?> c = Class.forName(P + "client.gui." + screen);
                Object s = args.length == 0 ? c.getConstructor().newInstance() : c.getConstructor(UUID.class).newInstance(args);
                Minecraft.getInstance().setScreen((Screen) s);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                Minecraft.getInstance().gui.getChat().addMessage(Component.literal("§cNão consegui abrir essa tela do MCA."));
            }
        };
    }

    /** O MCA guarda no cliente os dados do jogador (como "aldeão"); se ainda não pediu, pede. */
    private static Object playerData(UUID me) {
        try {
            Class<?> client = Class.forName(P + "MCAClient");
            Optional<?> data = (Optional<?>) client.getMethod("getPlayerData", UUID.class).invoke(null, me);
            if (data.isPresent()) return data.get();
            if (System.currentTimeMillis() - lastRequest > 5000) {
                lastRequest = System.currentTimeMillis();
                Object req = Class.forName(P + "network.c2s.PlayerDataRequest").getConstructor(UUID.class).newInstance(me);
                Class<?> net = Class.forName(P + "cobalt.network.NetworkHandler");
                for (Method m : net.getMethods()) if (m.getName().equals("sendToServer")) m.invoke(null, req);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
        return null;
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(name);
        return m.invoke(target);
    }

    private static List<Row> marriage(UUID me) {
        List<Row> out = new ArrayList<>();
        List<String> how = List.of(
                "Converse e agrade um aldeão até o coração encher.",
                "Peça em namoro e depois dê um Anel de Noivado.",
                "Com o Anel de Casamento, vocês se casam.");
        // No mundo local, a árvore da família do servidor diz tudo (vale mesmo sem o modelo de aldeão no jogador).
        Row local = localMarriage(me, how);
        if (local != null) {
            out.add(local);
            return out;
        }
        Object data = playerData(me);
        if (data == null) {
            out.add(new Row("Casamento", List.of("Veja na árvore da família.")));
            return out;
        }
        try {
            Object rel = call(data, "getRelationships");
            String state = String.valueOf(call(rel, "getRelationshipState"));
            Optional<?> partner = (Optional<?>) call(rel, "getPartnerName");
            String name = partner.map(c -> ((Component) c).getString()).orElse("");
            switch (state) {
                case "MARRIED_TO_VILLAGER", "MARRIED_TO_PLAYER" -> {
                    out.add(new Row("❤ Casado(a) com " + name, List.of("Use \"Chamar família\" para trazer seu cônjuge.")));
                }
                case "ENGAGED" -> out.add(new Row("❤ Noivo(a) de " + name, List.of("Falta o Anel de Casamento.")));
                case "PROMISED" -> out.add(new Row("❤ Prometido(a) a " + name, how));
                case "WIDOW" -> out.add(new Row("Viúvo(a)", how));
                default -> out.add(new Row("Solteiro(a)", how));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            out.add(new Row("Casamento", how));
        }
        return out;
    }

    /** Lê a árvore da família do servidor integrado (só no mundo local); null fora dele ou se o MCA mudar. */
    private static Row localMarriage(UUID me, List<String> how) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) return null;
        try {
            Object tree = Class.forName(P + "server.world.data.FamilyTree")
                    .getMethod("get", net.minecraft.server.level.ServerLevel.class).invoke(null, server.overworld());
            Method getOrEmpty = tree.getClass().getMethod("getOrEmpty", UUID.class);
            Optional<?> node = (Optional<?>) getOrEmpty.invoke(tree, me);
            if (node.isEmpty()) return new Row("Solteiro(a)", how);
            Object n = node.get();
            String state = String.valueOf(call(n, "getRelationshipState"));
            UUID partner = (UUID) call(n, "partner");
            String name = "";
            if (partner != null && !partner.equals(new UUID(0L, 0L))) {
                Optional<?> p = (Optional<?>) getOrEmpty.invoke(tree, partner);
                if (p.isPresent()) name = String.valueOf(call(p.get(), "getName"));
            }
            int kids = ((java.util.Set<?>) call(n, "children")).size();
            String filhos = kids == 0 ? "Sem filhos" : kids == 1 ? "1 filho(a)" : kids + " filhos";
            return switch (state) {
                case "MARRIED_TO_VILLAGER", "MARRIED_TO_PLAYER" -> new Row("❤ Casado(a) com " + name,
                        List.of(filhos, "Use \"Chamar família\" para trazer seu cônjuge."));
                case "ENGAGED" -> new Row("❤ Noivo(a) de " + name, List.of("Falta o Anel de Casamento."));
                case "PROMISED" -> new Row("❤ Prometido(a) a " + name, how);
                case "WIDOW" -> new Row("Viúvo(a)", List.of(filhos));
                default -> new Row("Solteiro(a)", how);
            };
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static List<Row> rows() {
        List<Row> out = new ArrayList<>();
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return out;
        out.addAll(marriage(p.getUUID()));
        out.add(new Row("Árvore da família", List.of("Pais, cônjuge e filhos"), open("FamilyTreeScreen", p.getUUID())));
        out.add(new Row("Chamar família", List.of("Chama o cônjuge ou os filhos até você", "(como o Apito do MCA)"), open("WhistleScreen")));
        out.add(new Row("Aldeia", List.of("Reputação, cargo, população e construções", "da aldeia mais próxima"), open("BlueprintScreen")));
        out.add(new Row("Procurar aldeão", List.of("Encontre um aldeão pelo nome"), open("VillagerTrackerSearchScreen")));
        out.add(new Row("Buscar na família", List.of("Procure a árvore de qualquer aldeão"), open("FamilyTreeSearchScreen")));
        return out;
    }
}
