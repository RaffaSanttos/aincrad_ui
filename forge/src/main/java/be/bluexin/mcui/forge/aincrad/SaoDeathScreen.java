package be.bluexin.mcui.forge.aincrad;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Tela de morte do SAO: escurece a tela e mostra o painel "You are Dead".
 * Port do DeathGui do SAO UI. Clique ou Enter renasce; o botão de baixo volta ao menu.
 * Em mundo hardcore a tela do Minecraft continua (ver ClientSetup).
 */
public class SaoDeathScreen extends Screen {
    private static final ResourceLocation PANEL = new ResourceLocation("saoui", "textures/hud/buttons/death.png");
    private static final int PANEL_W = 280, PANEL_H = 100;
    private static final int FADE_TICKS = 40;

    private final Component cause;
    private int ticks;
    private boolean done;

    public SaoDeathScreen(Component cause) {
        super(Component.literal("You are Dead"));
        this.cause = cause;
    }

    @Override
    public void tick() {
        ticks++;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float fade = Mth.clamp((ticks + partialTick) / FADE_TICKS, 0f, 1f);
        // Escurece a tela aos poucos, com um vermelho bem fraco no fundo.
        g.fillGradient(0, 0, width, height, argb(fade * 0.75f, 0x200000), argb(fade * 0.85f, 0x000000));

        int x = width / 2 - PANEL_W / 2;
        int y = height / 2 - PANEL_H / 2 - 10;
        float alpha = Mth.clamp(fade * 1.5f, 0f, 1f);
        g.setColor(1f, 0.82f, 0.82f, alpha);
        g.blit(PANEL, x, y, PANEL_W, PANEL_H, 0, 0, 319, 129, 319, 129);
        g.setColor(1f, 1f, 1f, 1f);

        if (cause != null && alpha > 0.1f) {
            g.drawCenteredString(font, cause, width / 2, y + PANEL_H + 8, argb(alpha, 0xFFD0D0));
        }

        if (ticks > 20) {
            float blink = 0.55f + 0.45f * Mth.sin((ticks + partialTick) / 6f);
            g.drawCenteredString(font, Component.literal("Clique ou aperte Enter para renascer"),
                    width / 2, y + PANEL_H + 24, argb(blink, 0xFFFFFF));
            boolean hover = mouseY >= height - 24 && mouseY < height - 10
                    && Math.abs(mouseX - width / 2) < font.width("Voltar ao menu principal") / 2 + 4;
            g.drawCenteredString(font, Component.literal("Voltar ao menu principal"), width / 2, height - 20,
                    hover ? 0xFFFFE080 : 0xFFA0A0A0);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (ticks <= 20 || done) return true;
        if (mouseY >= height - 24 && mouseY < height - 10
                && Math.abs(mouseX - width / 2.0) < font.width("Voltar ao menu principal") / 2.0 + 4) {
            quitToTitle();
        } else {
            respawn();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ticks > 20 && !done && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE)) {
            respawn();
            return true;
        }
        return false; // ESC não fecha: igual à tela de morte do Minecraft
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void respawn() {
        done = true;
        SaoSounds.ui(SaoSounds.CONFIRM, 1f);
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.respawn();
            minecraft.setScreen(null);
        }
    }

    private void quitToTitle() {
        done = true;
        if (minecraft == null || minecraft.level == null) return;
        boolean local = minecraft.isLocalServer();
        minecraft.level.disconnect();
        if (local) {
            minecraft.clearLevel(new net.minecraft.client.gui.screens.GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
        } else {
            minecraft.clearLevel();
        }
        minecraft.setScreen(new TitleScreen());
    }

    private static int argb(float alpha, int rgb) {
        return ((int) (Mth.clamp(alpha, 0f, 1f) * 255) << 24) | (rgb & 0xFFFFFF);
    }
}
