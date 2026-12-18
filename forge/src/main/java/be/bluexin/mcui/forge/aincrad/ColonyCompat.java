package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.themes.miniscript.SocialSource.Row;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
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

    // ---------------------------------------------------------------- construtores

    /** Um material da obra: quanto a obra pede, quanto já está com o construtor, a caminho e com você. */
    public record Resource(ItemStack stack, int needed, int available, int delivering, int player) {
        /** O que ainda falta chegar ao construtor. */
        public int missing() {
            return Math.max(0, needed - available - delivering);
        }
    }

    /** Os materiais de uma etapa da obra (number começa em 1; current = a etapa em que o construtor está). */
    public record Stage(int number, boolean current, List<Resource> resources) {}

    /**
     * Uma cabana de construtor: quem trabalha nela, a obra atual e os materiais (os do Resource Scroll).
     * resources é a lista da obra inteira; stageList separa por etapa, quando dá para saber (só no single player).
     */
    public record Builder(BlockPos pos, String worker, String order, int progress, int stage, int stages,
                          List<Resource> resources, List<Stage> stageList, Object view) {}

    private static final java.util.Comparator<Resource> ORDER =
            // Primeiro o que falta e você tem para entregar; depois o que falta; por fim o que já chegou.
            java.util.Comparator.comparingInt((Resource r) -> r.missing() == 0 ? 2 : r.player() > 0 ? 0 : 1)
                    .thenComparing(r -> -r.missing())
                    .thenComparing(r -> r.stack().getHoverName().getString());

    /**
     * Etapas de cada construtor, lidas do servidor integrado (single player): o MineColonies só manda ao cliente
     * a lista somada; a divisão por etapa ("buckets") fica no servidor. Chave do material -> quantidade, por etapa.
     */
    private static final Map<BlockPos, List<Map<String, Integer>>> serverStages = new java.util.concurrent.ConcurrentHashMap<>();
    private static long lastStageRead;

    /** Só para o teste de dev: o que foi lido do servidor. */
    public static String debugStages() {
        return serverStages.toString();
    }

    private static Class<?> builderView, resourcesModule;

    /** Só para o teste de dev: dados de exemplo no lugar dos da colônia. */
    public static java.util.function.Supplier<List<Builder>> testBuilders;

    /** Todos os construtores da colônia mais próxima, com a lista de materiais que o cliente conhece. */
    public static List<Builder> builders() {
        if (testBuilders != null) return testBuilders.get();
        List<Builder> out = new ArrayList<>();
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !init()) return out;
        try {
            if (builderView == null) {
                builderView = Class.forName("com.minecolonies.core.colony.buildings.workerbuildings.BuildingBuilder$View");
                resourcesModule = Class.forName("com.minecolonies.core.colony.buildings.moduleviews.BuildingResourcesModuleView");
            }
            Object colony = colony(p);
            if (colony == null) return out;
            Map<?, ?> buildings = (Map<?, ?>) call(call(colony, "getClientBuildingManager"), "getBuildings");
            for (Object b : buildings.values()) {
                if (!builderView.isInstance(b)) continue;
                String worker = String.valueOf(call(b, "getWorkerName"));
                if (worker.isBlank() || worker.equals("null")) worker = "Sem construtor";
                Object module = call(b, "getModuleViewByType", resourcesModule);
                String order = null;
                int progress = 0, stage = 0, stages = 0;
                List<Resource> res = new ArrayList<>();
                Map<String, Object[]> byKey = new java.util.LinkedHashMap<>();
                if (module != null) {
                    int id = ((Number) call(module, "getWorkOrderId")).intValue();
                    Object wo = id == 0 ? null : call(colony, "getWorkOrder", id);
                    if (wo != null) order = ((net.minecraft.network.chat.Component) call(wo, "getDisplayName")).getString();
                    progress = ((Number) call(module, "getProgress")).intValue();
                    stage = ((Number) call(module, "getCurrentStage")).intValue();
                    stages = ((Number) call(module, "getTotalStages")).intValue();
                    Map<?, ?> resources = (Map<?, ?>) call(module, "getResources");
                    for (Map.Entry<?, ?> e : resources.entrySet()) {
                        Object r = e.getValue();
                        ItemStack stack = (ItemStack) call(r, "getItemStack");
                        Resource resource = new Resource(stack, ((Number) call(r, "getAmount")).intValue(),
                                ((Number) call(r, "getAvailable")).intValue(),
                                ((Number) call(r, "getAmountInDelivery")).intValue(), countInInventory(p, stack));
                        res.add(resource);
                        byKey.put(String.valueOf(e.getKey()), new Object[]{resource});
                    }
                }
                res.sort(ORDER);
                BlockPos pos = (BlockPos) call(b, "getID");
                List<Stage> stageList = splitStages(serverStages.get(pos), byKey, stage);
                out.add(new Builder(pos, worker, order, progress, stage, stages, res, stageList, b));
            }
            out.sort(java.util.Comparator.comparing(Builder::worker));
            readServerStages(colony, out);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return new ArrayList<>();
        }
        return out;
    }

    /**
     * Separa a lista da obra pelas etapas do servidor. O que já está com o construtor (ou a caminho) é contado
     * primeiro para a etapa atual e o resto passa para as seguintes. null quando não há etapas conhecidas.
     */
    private static List<Stage> splitStages(List<Map<String, Integer>> buckets, Map<String, Object[]> byKey, int finished) {
        if (buckets == null || buckets.isEmpty() || byKey.isEmpty()) return null;
        Map<String, int[]> left = new java.util.HashMap<>(); // chave -> {disponível, a caminho} ainda não usados
        for (Map.Entry<String, Object[]> e : byKey.entrySet()) {
            Resource r = (Resource) e.getValue()[0];
            left.put(e.getKey(), new int[]{r.available(), r.delivering()});
        }
        java.util.Set<String> used = new java.util.HashSet<>();
        List<Stage> out = new ArrayList<>();
        int n = finished + 1;
        for (Map<String, Integer> bucket : buckets) {
            List<Resource> list = new ArrayList<>();
            for (Map.Entry<String, Integer> e : bucket.entrySet()) {
                Object[] found = byKey.get(e.getKey());
                if (found == null || e.getValue() <= 0) continue;
                Resource r = (Resource) found[0];
                int need = e.getValue();
                int[] l = left.get(e.getKey());
                int av = Math.min(need, l[0]);
                l[0] -= av;
                int del = Math.min(need - av, l[1]);
                l[1] -= del;
                list.add(new Resource(r.stack(), need, av, del, r.player()));
                used.add(e.getKey());
            }
            if (!list.isEmpty()) {
                list.sort(ORDER);
                out.add(new Stage(n, out.isEmpty(), list));
            }
            n++;
        }
        // Materiais que nenhuma etapa listou (não deveria acontecer): vão num grupo à parte, número 0.
        List<Resource> rest = new ArrayList<>();
        for (Map.Entry<String, Object[]> e : byKey.entrySet()) {
            if (!used.contains(e.getKey())) rest.add((Resource) e.getValue()[0]);
        }
        if (!rest.isEmpty()) {
            rest.sort(ORDER);
            out.add(new Stage(0, false, rest));
        }
        return out.isEmpty() ? null : out;
    }

    /** No single player, copia (na thread do servidor) as etapas de cada construtor para serverStages. */
    private static void readServerStages(Object colonyView, List<Builder> builders) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null || builders.isEmpty() || System.currentTimeMillis() - lastStageRead < 900) return;
        lastStageRead = System.currentTimeMillis();
        try {
            int id = ((Number) call(colonyView, "getID")).intValue();
            Object dim = call(colonyView, "getDimension");
            List<BlockPos> positions = builders.stream().map(Builder::pos).toList();
            server.execute(() -> {
                try {
                    Object manager = getInstance.invoke(null);
                    Object colony = null;
                    for (Method m : manager.getClass().getMethods()) {
                        if (m.getName().equals("getColonyByDimension") && m.getParameterCount() == 2) colony = m.invoke(manager, id, dim);
                    }
                    if (colony == null) return;
                    Object buildings = call(colony, "getServerBuildingManager");
                    Class<?> moduleClass = Class.forName("com.minecolonies.core.colony.buildings.modules.BuildingResourcesModule");
                    java.lang.reflect.Field bucketsField = moduleClass.getDeclaredField("buckets");
                    bucketsField.setAccessible(true);
                    for (BlockPos pos : positions) {
                        Object building = call(buildings, "getBuilding", pos);
                        Object module = building == null ? null : call(building, "getFirstModuleOccurance", moduleClass);
                        if (module == null) {
                            serverStages.remove(pos);
                            continue;
                        }
                        List<Map<String, Integer>> copy = new ArrayList<>();
                        for (Object bucket : (java.util.Collection<?>) bucketsField.get(module)) {
                            Map<?, ?> map = (Map<?, ?>) call(bucket, "getResourceMap");
                            Map<String, Integer> m = new java.util.LinkedHashMap<>();
                            for (Map.Entry<?, ?> e : map.entrySet()) m.put(String.valueOf(e.getKey()), ((Number) e.getValue()).intValue());
                            copy.add(m);
                        }
                        serverStages.put(pos, copy);
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    if (testBuilders == null && System.getProperty("aincradui.selftest.builders") != null) e.printStackTrace();
                }
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
    }

    private static int countInInventory(LocalPlayer p, ItemStack want) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (!s.isEmpty() && ItemStack.isSameItem(s, want)) n += s.getCount();
        return n;
    }

    /** Pede ao servidor a lista atualizada do construtor (o mesmo que a tela do Resource Scroll faz ao abrir). */
    public static void requestUpdate(Builder b) {
        try {
            Object msg = Class.forName("com.minecolonies.core.network.messages.server.colony.building.MarkBuildingDirtyMessage")
                    .getConstructor(Class.forName("com.minecolonies.api.colony.buildings.views.IBuildingView")).newInstance(b.view());
            Object net = Class.forName("com.minecolonies.core.Network").getMethod("getNetwork").invoke(null);
            call(net, "sendToServer", msg);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
    }

    /** Abre a tela original do MineColonies com a lista do construtor. */
    public static void openNativeList(Builder b) {
        try {
            Class<?> c = Class.forName("com.minecolonies.core.client.gui.WindowResourceList");
            Object w = c.getConstructors()[0].newInstance(b.view(), new java.util.HashMap<String, Integer>());
            call(w, "open");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Minecraft.getInstance().gui.getChat().addMessage(net.minecraft.network.chat.Component.literal("§cNão consegui abrir a lista do MineColonies."));
        }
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

            List<Builder> builders = builders();
            if (!builders.isEmpty()) {
                List<String> desc = new ArrayList<>();
                for (Builder b : builders) {
                    int missing = 0;
                    for (Resource r : b.resources()) if (r.missing() > 0) missing++;
                    desc.add(b.worker() + ": " + (b.order() == null ? "sem obra" : b.order() + " (" + b.progress() + "%)")
                            + (missing > 0 ? ", faltam " + missing + " itens" : ""));
                }
                out.add(new Row("Construtores (" + builders.size() + ")", desc, () -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.setScreen(new SaoBuilderScreen(mc.screen));
                }));
            }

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
