package be.bluexin.mcui.forge.aincrad;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Janela de diálogo do SAO (Popup.kt do original): painel claro por cima da tela anterior,
 * com título, descrição e uma coluna de opções. Escolher uma opção volta para a tela anterior
 * e roda a ação (que pode abrir outro popup). ESC cancela.
 */
public class SaoPopup extends Screen {
    public record Option(String label, String icon, ItemStack item, Runnable action) {}

    private static final int W = 190;
    private final Screen parent;
    private final ItemStack item;
    private final List<Component> lines;
    private final List<Option> options = new ArrayList<>();
    private final long openedAt = System.currentTimeMillis();
    private List<FormattedCharSequence> wrapped = List.of();
    private int panelX, panelY, panelH;

    public SaoPopup(Screen parent, String title, ItemStack item, List<Component> lines) {
        super(Component.literal(title));
        this.parent = parent;
        this.item = item;
        this.lines = lines;
    }

    public SaoPopup option(String label, String icon, Runnable action) {
        options.add(new Option(label, icon, ItemStack.EMPTY, action));
        return this;
    }

    public SaoPopup option(String label, ItemStack item, Runnable action) {
        options.add(new Option(label, null, item, action));
        return this;
    }

    /** Abre o popup com o som do SAO. */
    public void open() {
        SaoSounds.ui(SaoSounds.MENU_POPUP, 0.7f);
        minecraft().setScreen(this);
    }

    private static net.minecraft.client.Minecraft minecraft() {
        return net.minecraft.client.Minecraft.getInstance();
    }

    @Override
    protected void init() {
        wrapped = new ArrayList<>();
        for (Component c : lines) wrapped.addAll(font.split(c, W - 20));
        if (wrapped.size() > 8) wrapped = new ArrayList<>(wrapped.subList(0, 8));
        int textH = wrapped.size() * 10;
        panelH = 30 + textH + (textH > 0 ? 6 : 0) + options.size() * 22 + 6;
        panelX = width / 2 - W / 2;
        panelY = Math.max(4, height / 2 - panelH / 2);

        int y = panelY + 30 + textH + (textH > 0 ? 6 : 0);
        int i = 0;
        for (Option o : options) {
            SaoButton b = new SaoButton(panelX + 12, y, W - 24, o.label(), "", () -> choose(o)).appear(40 * i++);
            if (o.icon() != null) b.icon(o.icon());
            if (!o.item().isEmpty()) b.icon(o.item());
            addRenderableWidget(b);
            y += 22;
        }
    }

    private void choose(Option o) {
        minecraft.setScreen(parent);
        if (o.action() != null) o.action().run();
    }

    @Override
    public void resize(net.minecraft.client.Minecraft mc, int w, int h) {
        parent.resize(mc, w, h);
        super.resize(mc, w, h);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        parent.render(g, -1, -1, partialTick);
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        float t = Mth.clamp((System.currentTimeMillis() - openedAt) / 150f, 0f, 1f);
        g.fill(0, 0, width, height, ((int) (t * 0x70) << 24));

        // Painel: corpo claro + barra de título.
        g.setColor(1f, 1f, 1f, 0.95f * t);
        g.blit(SaoHud.GUI, panelX, panelY, W, panelH, 0, 46, 199, 69, 256, 256);
        g.setColor(1f, 1f, 1f, 1f);
        g.fill(panelX, panelY, panelX + W, panelY + 2, SaoTitleScreen.argb(t, 0xFFBA66));
        int titleX = panelX + 10;
        if (!item.isEmpty()) {
            g.renderItem(item, panelX + 8, panelY + 7);
            titleX = panelX + 28;
        }
        String title = font.plainSubstrByWidth(getTitle().getString(), panelX + W - 8 - titleX);
        g.drawString(font, title, titleX, panelY + 11, SaoTitleScreen.argb(t, 0x202020), false);
        g.fill(panelX + 8, panelY + 25, panelX + W - 8, panelY + 26, SaoTitleScreen.argb(t * 0.4f, 0x000000));

        int y = panelY + 31;
        for (FormattedCharSequence line : wrapped) {
            g.drawString(font, line, panelX + 10, y, SaoTitleScreen.argb(t, 0x505050), false);
            y += 10;
        }
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().popPose();
    }

    @Override
    public void onClose() {
        SaoSounds.ui(SaoSounds.DIALOG_CLOSE, 0.8f);
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return parent.isPauseScreen();
    }
}
