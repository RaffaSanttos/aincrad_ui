package be.bluexin.mcui.forge.aincrad;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Sons do SAO UI. Os eventos não entram no registro de sons: o mod é só de cliente,
 * e um registro a mais quebraria a entrada em servidores sem o mod. O SoundManager
 * acha o som direto pelo sounds.json.
 */
public final class SaoSounds {
    public static final SoundEvent CONFIRM = event("confirm");
    public static final SoundEvent DIALOG_CLOSE = event("dialog_close");
    public static final SoundEvent MENU_POPUP = event("menu_popup");
    public static final SoundEvent MESSAGE = event("message");
    public static final SoundEvent ORB_DROPDOWN = event("orb_dropdown");
    public static final SoundEvent PARTICLES_DEATH = event("particles_death");

    private SaoSounds() {}

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(new ResourceLocation("saoui", name));
    }

    /** Som de interface (sem posição). */
    public static void ui(SoundEvent sound, float volume) {
        if (!be.bluexin.mcui.config.OptionCore.SOUND_EFFECTS.isEnabled()) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1f, volume));
    }

    /** Som no mundo, numa posição. */
    public static void at(SoundEvent sound, double x, double y, double z, float volume) {
        if (!be.bluexin.mcui.config.OptionCore.SOUND_EFFECTS.isEnabled()) return;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.NEUTRAL,
                volume, 0.95f + RandomSource.create().nextFloat() * 0.1f, RandomSource.create(), x, y, z));
    }
}
