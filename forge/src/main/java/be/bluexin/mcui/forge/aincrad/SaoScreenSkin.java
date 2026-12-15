package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.EditServerScreen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Visual do SAO por cima de telas do Minecraft que têm lógica própria demais para reescrever
 * (lista de mundos, lista de servidores): troca o fundo de terra pelo panorama do SAO e desenha
 * os botões no estilo SAO. Os botões originais continuam fazendo o trabalho; o botão SAO só
 * repassa o clique e copia deles a posição, o texto e se está ativo.
 */
public final class SaoScreenSkin {
    private SaoScreenSkin() {}

    private static boolean skinned(Screen screen) {
        if (!OptionCore.SAO_WORLD_SCREENS.isEnabled() || SaoTitleScreen.showVanilla) return false;
        if (Minecraft.getInstance().level != null) return false; // só fora do mundo
        return screen instanceof SelectWorldScreen || screen instanceof JoinMultiplayerScreen
                || screen instanceof EditWorldScreen || screen instanceof EditServerScreen
                || screen instanceof DirectJoinServerScreen || screen instanceof ConnectScreen;
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!skinned(event.getScreen())) return;
        List<GuiEventListener> current = new ArrayList<>(event.getListenersList());
        for (GuiEventListener l : current) {
            if (l instanceof AbstractSelectionList<?> list) {
                list.setRenderBackground(false);
                list.setRenderTopAndBottom(false);
            } else if (l.getClass() == Button.class) {
                event.removeListener(l);
                event.addListener(new Skin((Button) l));
            }
        }
    }

    @SubscribeEvent
    public static void onRenderPre(ScreenEvent.Render.Pre event) {
        Screen s = event.getScreen();
        if (skinned(s)) SaoTitleScreen.backdrop(event.getGuiGraphics(), s.width, s.height, event.getPartialTick());
    }

    /** Algumas telas desenham a terra por cima; cobre de novo (sem girar o panorama outra vez). */
    @SubscribeEvent
    public static void onBackground(ScreenEvent.BackgroundRendered event) {
        Screen s = event.getScreen();
        if (skinned(s)) SaoTitleScreen.backdrop(event.getGuiGraphics(), s.width, s.height, 0f);
    }

    /** Botão no estilo SAO que espelha um botão do Minecraft. */
    private static final class Skin extends AbstractButton {
        private final Button original;
        private float hoverAnim;

        Skin(Button original) {
            super(original.getX(), original.getY(), original.getWidth(), original.getHeight(), original.getMessage());
            this.original = original;
            sync();
        }

        private void sync() {
            setX(original.getX());
            setY(original.getY());
            setWidth(original.getWidth());
            setMessage(original.getMessage());
            active = original.active;
            visible = original.visible;
            setTooltip(original.getTooltip());
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            sync();
            super.render(g, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            sync();
            return super.mouseClicked(mx, my, button);
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            sync();
            return super.keyPressed(key, scan, mods);
        }

        @Override
        public void onPress() {
            original.onPress();
        }

        @Override
        public void playDownSound(SoundManager manager) {
            SaoSounds.ui(SaoSounds.CONFIRM, 1f);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hot = isHoveredOrFocused() && active;
            hoverAnim = Mth.clamp(hoverAnim + (hot ? 0.2f : -0.2f), 0f, 1f);
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            float a = active ? 1f : 0.45f;

            g.setColor(1f, 1f, 1f, (0.72f + 0.28f * hoverAnim) * a);
            g.blit(SaoHud.GUI, x, y, w, h, 0, 46, 199, 69, 256, 256);
            g.setColor(1f, 1f, 1f, 1f);
            if (hoverAnim > 0) {
                int strip = ((int) (hoverAnim * 255) << 24) | 0xFFBA66;
                g.fill(x, y, x + 3, y + h, strip);
                g.fill(x, y + h - 1, x + w, y + h, (((int) (hoverAnim * 160)) << 24) | 0xFFBA66);
            }
            var font = Minecraft.getInstance().font;
            String label = font.plainSubstrByWidth(getMessage().getString(), w - 8);
            int color = !active ? 0xFF8A8A8A : hot ? 0xFF1A1A1A : 0xFF404040;
            g.drawString(font, label, x + w / 2 - font.width(label) / 2, y + (h - 8) / 2, color, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
