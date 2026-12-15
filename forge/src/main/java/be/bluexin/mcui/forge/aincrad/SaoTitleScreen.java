package be.bluexin.mcui.forge.aincrad;

import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.ModListScreen;

/**
 * Tela inicial no estilo SAO: o panorama do Minecraft com um véu azul escuro, o título e
 * uma coluna de botões redondos do menu do SAO. "Menu do Minecraft" volta para a tela normal.
 */
public class SaoTitleScreen extends Screen {
    static final PanoramaRenderer PANORAMA = new PanoramaRenderer(TitleScreen.CUBE_MAP);

    /** true depois de escolher "Menu do Minecraft": a tela normal aparece até reiniciar o jogo. */
    public static boolean showVanilla;

    private long openedAt;

    public SaoTitleScreen() {
        super(Component.literal("Aincrad"));
    }

    @Override
    protected void init() {
        if (openedAt == 0) {
            openedAt = System.currentTimeMillis();
            SaoSounds.ui(SaoSounds.MENU_POPUP, 0.8f);
        }
        int x = width / 2 - 70;
        int y = height / 2 - 30;
        int step = 26;
        addRenderableWidget(new SaoButton(x, y, "Link Start", "Um jogador",
                () -> minecraft.setScreen(new SelectWorldScreen(this))));
        addRenderableWidget(new SaoButton(x, y + step, "Multijogador", "Servidores",
                () -> minecraft.setScreen(new JoinMultiplayerScreen(this))));
        addRenderableWidget(new SaoButton(x, y + step * 2, "Opções", "Configurações do jogo",
                () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));
        addRenderableWidget(new SaoButton(x, y + step * 3, "Mods", "Lista de mods",
                () -> minecraft.setScreen(new ModListScreen(this))));
        addRenderableWidget(new SaoButton(x, y + step * 4, "Menu do Minecraft", "Tela inicial normal",
                () -> { showVanilla = true; minecraft.setScreen(new TitleScreen()); }));
        addRenderableWidget(new SaoButton(x, y + step * 5, "Log Out", "Sair do jogo", () -> new SaoPopup(this, "Log Out", net.minecraft.world.item.ItemStack.EMPTY,
                java.util.List.of(net.minecraft.network.chat.Component.literal("Deseja mesmo fechar o jogo?")))
                .option("Sair", "logout", () -> minecraft.stop())
                .option("Cancelar", "cancel", null)
                .open()));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float fade = Mth.clamp((System.currentTimeMillis() - openedAt) / 1200f, 0f, 1f);
        backdrop(g, width, height, partialTick);

        // Título
        float a = fade;
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f - 78, 0);
        g.pose().scale(3f, 3f, 1f);
        g.drawCenteredString(font, "AINCRAD", 0, 0, argb(a, 0xFFFFFF));
        g.pose().popPose();
        g.drawCenteredString(font, "S W O R D   A R T   O N L I N E", width / 2, height / 2 - 48, argb(a * 0.8f, 0x9ED8FF));
        g.fill(width / 2 - 90, height / 2 - 38, width / 2 + 90, height / 2 - 37, argb(a * 0.5f, 0xFFFFFF));

        g.drawString(font, "Minecraft " + SharedConstants.getCurrentVersion().getName() + " · Aincrad UI",
                2, height - 10, argb(0.6f, 0xFFFFFF), false);

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Fundo do SAO: panorama girando com um véu azul escuro. spin = 0 redesenha sem girar. */
    static void backdrop(GuiGraphics g, int width, int height, float spin) {
        PANORAMA.render(spin, 1f);
        g.fillGradient(0, 0, width, height, 0xB0081428, 0xD0020610);
    }

    static int argb(float alpha, int rgb) {
        return ((int) (Mth.clamp(alpha, 0f, 1f) * 255) << 24) | (rgb & 0xFFFFFF);
    }
}
