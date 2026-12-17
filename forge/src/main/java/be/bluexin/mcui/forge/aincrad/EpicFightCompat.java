package be.bluexin.mcui.forge.aincrad;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

/**
 * Ponte opcional com o Epic Fight, sem depender do jar dele. Lê a estamina do jogador local
 * (ClientEngine.getInstance().getPlayerPatch().getStamina()/getMaxStamina()) para a barra do tema,
 * e esconde a barra de estamina própria do Epic Fight (a camada "epicfight:stamina_bar"), que o HUD
 * passa a mostrar embaixo da vida. Sem o mod, ou se algo mudar nele, a ponte se desliga sozinha.
 */
public final class EpicFightCompat {
    private static final ResourceLocation STAMINA_OVERLAY = new ResourceLocation("epicfight", "stamina_bar");

    private static boolean tried, ok;
    private static Method getInstance, getPlayerPatch, getStamina, getMaxStamina;

    private EpicFightCompat() {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("epicfight")) return false;
        try {
            Class<?> engine = Class.forName("yesman.epicfight.client.ClientEngine");
            getInstance = engine.getMethod("getInstance");
            getPlayerPatch = engine.getMethod("getPlayerPatch");
            Class<?> patch = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
            getStamina = patch.getMethod("getStamina");
            getMaxStamina = patch.getMethod("getMaxStamina");
            ok = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ok = false;
        }
        return ok;
    }

    public static boolean present() {
        return init();
    }

    /** {atual, máxima}, ou null se não houver estamina agora. */
    public static float[] stamina() {
        if (!init()) return null;
        try {
            Object engine = getInstance.invoke(null);
            if (engine == null) return null;
            Object patch = getPlayerPatch.invoke(engine);
            if (patch == null) return null;
            float max = (Float) getMaxStamina.invoke(patch);
            if (max <= 0) return null;
            return new float[]{(Float) getStamina.invoke(patch), max};
        } catch (ReflectiveOperationException | RuntimeException e) {
            ok = false; // versão do Epic Fight diferente: some a barra em vez de quebrar o HUD
            return null;
        }
    }

    /** Esconde a barra do Epic Fight enquanto a nossa estiver funcionando. */
    @SubscribeEvent
    public static void hideOwnBar(RenderGuiOverlayEvent.Pre event) {
        if (ok && STAMINA_OVERLAY.equals(event.getOverlay().id())) event.setCanceled(true);
    }
}
