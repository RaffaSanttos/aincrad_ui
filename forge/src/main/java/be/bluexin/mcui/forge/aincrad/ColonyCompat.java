package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.themes.miniscript.SocialSource.Row;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Ponte opcional com o MineColonies, sem depender do jar: lê a colônia mais próxima que o cliente conhece
 * (nome, cidadãos, felicidade, ataque) e abre as telas da Prefeitura pelo menu SAO.
 * O cliente só conhece a colônia depois de passar perto dela; se o mod mudar, a ponte se desliga.
 */
public final class ColonyCompat {
    private static boolean tried, ok;
    private static Method getInstance, getClosestView, getViews;

    private ColonyCompat() {}

    public static boolean present() {
        return ModList.get().isLoaded("minecolonies");
    }

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        try {
            Class<?> mgr = Class.forName("com.minecolonies.api.colony.IColonyManager");
            getInstance = mgr.getMethod("getInstance");
            getClosestView = mgr.getMethod("getClosestColonyView", Level.class, BlockPos.class);
            getViews = mgr.getMethod("getColonyViews", Level.class);
            ok = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            ok = false;
        }
        return ok;
    }

    private static Object call(Object target, String name, Object... args) throws ReflectiveOperationException {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(target, args);
        }
        throw new NoSuchMethodException(name);
    }

    /** A colônia do jogador: a mais próxima que o cliente conhece (normalmente a dele). */
    private static Object colony(LocalPlayer p) throws ReflectiveOperationException {
        Object manager = getInstance.invoke(null);
        Object view = getClosestView.invoke(manager, p.level(), p.blockPosition());
        if (view == null) {
            List<?> all = (List<?>) getViews.invoke(manager, p.level());
            if (all != null && !all.isEmpty()) view = all.get(0);
        }
        return view;
    }

    private static Object townHall(Object colony) {
        try {
            Object manager = call(colony, "getClientBuildingManager");
            return call(manager, "getTownHall");
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Abre uma janela do BlockUI que recebe a view da Prefeitura no construtor. */
    private static Runnable window(String className, Object townHall) {
        return () -> {
            try {
                Class<?> c = Class.forName(className);
                Object w = c.getConstructors()[0].newInstance(townHall);
                call(w, "open");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                Minecraft.getInstance().gui.getChat().addMessage(net.minecraft.network.chat.Component.literal("§cNão consegui abrir essa tela da colônia."));
            }
        };
    }

    public static List<Row> rows() {
        List<Row> out = new ArrayList<>();
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !init()) return out;
        try {
            Object colony = colony(p);
            if (colony == null) {
                out.add(new Row("Nenhuma colônia por perto", List.of(
                        "Funde uma colônia com o Construtor de Colônias",
                        "ou chegue perto da sua para o menu conhecê-la.")));
                return out;
            }
            String name = String.valueOf(call(colony, "getName"));
            int citizens = ((Number) call(colony, "getCitizenCount")).intValue();
            int limit = ((Number) call(colony, "getCitizenCountLimit")).intValue();
            double happiness = ((Number) call(colony, "getOverallHappiness")).doubleValue();
            boolean raid = Boolean.TRUE.equals(call(colony, "isRaiding"));
            BlockPos center = (BlockPos) call(colony, "getCenter");
            int dist = (int) Math.sqrt(p.blockPosition().distSqr(center));

            out.add(new Row(name, List.of("Centro: " + center.getX() + ", " + center.getY() + ", " + center.getZ(), "A " + dist + " blocos daqui")));
            out.add(new Row("Cidadãos: " + citizens + "/" + limit));
            out.add(new Row(String.format(java.util.Locale.ROOT, "Felicidade: %.1f/10", happiness)));
            if (raid) out.add(new Row("⚠ A colônia está sendo atacada!"));
            int unemployed = 0;
            try {
                Map<?, ?> all = (Map<?, ?>) call(colony, "getCitizens");
                for (Object c : all.values()) {
                    Object job = call(c, "getJob");
                    if (job == null || String.valueOf(job).isEmpty()) unemployed++;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
            if (unemployed > 0) out.add(new Row("Desempregados: " + unemployed, List.of("Construa ou melhore prédios com vagas.")));

            Object hall = townHall(colony);
            if (hall != null) {
                out.add(new Row("Prefeitura", List.of("Visão geral da colônia"), window("com.minecolonies.core.client.gui.townhall.WindowMainPage", hall)));
                out.add(new Row("Cidadãos", List.of("Lista, empregos e felicidade de cada um"), window("com.minecolonies.core.client.gui.townhall.WindowCitizenPage", hall)));
                out.add(new Row("Estatísticas", List.of("Produção e números da colônia"), window("com.minecolonies.core.client.gui.townhall.WindowStatsPage", hall)));
                out.add(new Row("Informações", List.of("Eventos e avisos recentes"), window("com.minecolonies.core.client.gui.townhall.WindowInfoPage", hall)));
            } else {
                out.add(new Row("Sem Prefeitura", List.of("Construa a Prefeitura para abrir as telas da colônia por aqui.")));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            out.add(new Row("Colônia indisponível", List.of("O MineColonies mudou; a ponte se desligou.")));
        }
        return out;
    }
}
