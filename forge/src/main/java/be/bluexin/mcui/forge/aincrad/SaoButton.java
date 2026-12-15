package be.bluexin.mcui.forge.aincrad;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Botão do menu do SAO: orbe redondo (com ícone, se houver) + painel claro com o nome.
 * Ao passar o mouse o painel desliza, ganha uma faixa laranja e mostra uma dica à direita.
 * Entra deslizando da esquerda, com atraso opcional (para colunas entrarem em cascata).
 */
public class SaoButton extends AbstractButton {
    private final String hint;
    private final Runnable action;
    private ResourceLocation icon;
    private ItemStack itemIcon = ItemStack.EMPTY;
    private float hoverAnim;
    private boolean selected;
    private long born = System.currentTimeMillis();
    private int delayMs;

    public SaoButton(int x, int y, String label, String hint, Runnable action) {
        this(x, y, 140, label, hint, action);
    }

    public SaoButton(int x, int y, int width, String label, String hint, Runnable action) {
        super(x, y, width, 22, Component.literal(label));
        this.hint = hint;
        this.action = action;
    }

    /** Marca como aberto (submenu atual): fica aceso como no hover. */
    public SaoButton setSelected(boolean selected) {
        this.selected = selected;
        return this;
    }

    /** Ícone branco do SAO (textures/sao/menu/nome.png) dentro do orbe. */
    public SaoButton icon(String name) {
        this.icon = menuIcon(name);
        return this;
    }

    /** Ícone de item dentro do orbe. */
    public SaoButton icon(ItemStack stack) {
        this.itemIcon = stack;
        return this;
    }

    /** Anima a entrada a partir de agora, depois de delayMs. */
    public SaoButton appear(int delayMs) {
        this.born = System.currentTimeMillis();
        this.delayMs = delayMs;
        return this;
    }

    public static ResourceLocation menuIcon(String name) {
        return new ResourceLocation("saoui", "textures/sao/menu/icons/" + name + ".png");
    }

    @Override
    public void onPress() {
        if (action != null) action.run();
    }

    @Override
    public void playDownSound(SoundManager manager) {
        SaoSounds.ui(SaoSounds.CONFIRM, 1f);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float in = Mth.clamp((System.currentTimeMillis() - born - delayMs) / 180f, 0f, 1f);
        if (in <= 0f) return;
        float ease = 1f - (1f - in) * (1f - in);
        float a = alpha * ease * (active ? 1f : 0.6f);

        boolean hot = (isHoveredOrFocused() && active) || selected;
        hoverAnim = Mth.clamp(hoverAnim + (hot ? 0.2f : -0.2f), 0f, 1f);
        int x = getX() - (int) ((1f - ease) * 12), y = getY();
        int shift = (int) (hoverAnim * 6);
        int panelW = width - 28;

        // Orbe
        float r = Mth.lerp(hoverAnim, 0.80f, 1f), gr = Mth.lerp(hoverAnim, 0.80f, 0.73f), b = Mth.lerp(hoverAnim, 0.80f, 0.40f);
        g.setColor(r, gr, b, a);
        g.blit(SaoHud.GUI, x, y + 1, 20, 20, 0, 25, 20, 20, 256, 256);
        if (icon != null) {
            float c = hot ? 1f : 0.35f;
            g.setColor(c, c, c, a);
            g.blit(icon, x + 3, y + 4, 14, 14, 0, 0, 64, 64, 64, 64);
        }
        // Painel
        g.setColor(1f, 1f, 1f, (0.75f + 0.25f * hoverAnim) * a);
        g.blit(SaoHud.GUI, x + 24 + shift, y + 2, panelW, 18, 0, 46, 199, 69, 256, 256);
        g.setColor(1f, 1f, 1f, 1f);
        if (!itemIcon.isEmpty() && a > 0.5f) g.renderItem(itemIcon, x + 2, y + 3);
        if (hoverAnim > 0) {
            g.fill(x + 24 + shift, y + 2, x + 26 + shift, y + 20, ((int) (hoverAnim * a * 255) << 24) | 0xFFBA66);
        }

        var font = Minecraft.getInstance().font;
        int textAlpha = Math.max(4, (int) (a * 255)) << 24;
        String label = font.plainSubstrByWidth(getMessage().getString(), panelW - 10);
        g.drawString(font, label, x + 30 + shift, y + 7, textAlpha | (hot ? 0x1A1A1A : 0x404040), false);
        if (hint != null && !hint.isEmpty() && hoverAnim > 0.5f && isHoveredOrFocused()) {
            int ha = (int) ((hoverAnim - 0.5f) * 2f * 0.8f * a * 255);
            g.drawString(font, hint, x + width + 2 + shift, y + 7, (Math.max(4, ha) << 24) | 0xFFFFFF, false);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
