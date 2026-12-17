package be.bluexin.mcui.forge.aincrad;

import kotlin.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Ponte opcional com o Epic Arcana (mod id "grimal"), sem depender do jar dele. Lê a mana do cliente
 * (ClientManaData.getPlayerMana/getPlayerMaxMana) para a barra do HUD, esconde a barra própria dele
 * (camada "grimal:mana_hud") e abre as telas do Grimório de Aptidões pelo menu SAO.
 * Se o mod faltar ou mudar, a ponte se desliga sozinha.
 */
public final class ArcanaCompat {
    private static final ResourceLocation MANA_OVERLAY = new ResourceLocation("grimal", "mana_hud");
    private static final String[] CATEGORIES = {"flow", "power", "body", "mystic"};
    private static final String[] CATEGORY_KEYS = {
            "grimal.skill_tree.controle_de_fluxo", "grimal.skill_tree.poder_arcano",
            "grimal.skill_tree.sintonia_corporal", "grimal.skill_tree.percepcao_mistica"};

    private static boolean tried, ok;
    private static Method getMana, getMaxMana;
    private static Constructor<?> treeScreen, categoryScreen;

    private ArcanaCompat() {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("grimal")) return false;
        try {
            Class<?> data = Class.forName("com.razor.grimal.mana.ClientManaData");
            getMana = data.getMethod("getPlayerMana");
            getMaxMana = data.getMethod("getPlayerMaxMana");
            ok = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ok = false;
        }
        try {
            treeScreen = Class.forName("com.razor.grimal.screen.SkillTreeScreen").getConstructor();
            categoryScreen = Class.forName("com.razor.grimal.screen.CategorySkillScreen").getConstructor(String.class, Screen.class);
        } catch (ReflectiveOperationException | RuntimeException e) {
            treeScreen = null; // sem as telas, só fica a barra
            categoryScreen = null;
        }
        return ok;
    }

    public static boolean present() {
        return init();
    }

    /** {atual, máxima}, ou null. */
    public static float[] mana() {
        if (!init() || Minecraft.getInstance().player == null) return null;
        try {
            int max = (Integer) getMaxMana.invoke(null);
            if (max <= 0) return null;
            return new float[]{(Integer) getMana.invoke(null), max};
        } catch (ReflectiveOperationException | RuntimeException e) {
            ok = false;
            return null;
        }
    }

    /** Grimório de Aptidões e as 4 categorias, com o nome traduzido do próprio mod (sem as cores §). */
    public static List<Pair<String, Runnable>> menus() {
        List<Pair<String, Runnable>> list = new ArrayList<>();
        if (!init() || treeScreen == null) return list;
        list.add(new Pair<>("Grimório", () -> open(() -> (Screen) treeScreen.newInstance())));
        if (categoryScreen != null) {
            for (int i = 0; i < CATEGORIES.length; i++) {
                String id = CATEGORIES[i], key = CATEGORY_KEYS[i];
                // O nome é resolvido ao montar o menu, já com o idioma carregado.
                String name = ChatFormatting.stripFormatting(I18n.get(key));
                list.add(new Pair<>(name == null || name.equals(key) ? id : name,
                        () -> open(() -> (Screen) categoryScreen.newInstance(id, treeScreen.newInstance()))));
            }
        }
        return list;
    }

    private interface ScreenFactory {
        Screen make() throws ReflectiveOperationException;
    }

    private static void open(ScreenFactory factory) {
        try {
            Minecraft.getInstance().setScreen(factory.make());
        } catch (ReflectiveOperationException | RuntimeException e) {
            be.bluexin.mcui.Constants.LOG.warn("Epic Arcana: não abriu a tela de magia", e);
        }
    }

    /** Esconde a barra de mana do Epic Arcana enquanto a nossa estiver funcionando. */
    @SubscribeEvent
    public static void hideOwnBar(RenderGuiOverlayEvent.Pre event) {
        if (ok && MANA_OVERLAY.equals(event.getOverlay().id())) event.setCanceled(true);
    }
}
