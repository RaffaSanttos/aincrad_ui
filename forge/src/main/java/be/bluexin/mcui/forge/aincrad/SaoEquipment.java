package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.ArrayList;
import java.util.List;

/**
 * Equipamento e efeitos em detalhe: a faixa de durabilidade do HUD (embaixo, no centro) e o
 * painel "Status" do menu Perfil (efeitos com nível e tempo, durabilidade de cada peça).
 */
public final class SaoEquipment {
    static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final String[] SLOT_NAMES = {"Cabeça", "Peito", "Pernas", "Pés", "Mão", "Mão sec."};

    private SaoEquipment() {}

    // ---------------------------------------------------------------- utilitários

    /** Cor do número de durabilidade: verde, amarelo, laranja, vermelho (pisca abaixo de 10%). */
    static int durabilityColor(ItemStack s) {
        float pct = 1f - s.getDamageValue() / (float) s.getMaxDamage();
        if (pct <= 0.1f) {
            boolean on = (System.currentTimeMillis() / 400) % 2 == 0;
            return on ? 0xFFFF4040 : 0xFF902020;
        }
        if (pct <= 0.25f) return 0xFFFF9A3A;
        if (pct <= 0.5f) return 0xFFF5DB4A;
        return 0xFF93F43E;
    }

    static String durabilityText(ItemStack s) {
        return String.valueOf(s.getMaxDamage() - s.getDamageValue());
    }

    /** "Força II" */
    static Component effectName(MobEffectInstance inst) {
        Component name = inst.getEffect().getDisplayName();
        int lvl = inst.getAmplifier() + 1;
        if (lvl <= 1) return name;
        Component roman = lvl <= 10 ? Component.translatable("enchantment.level." + lvl) : Component.literal(String.valueOf(lvl));
        return Component.empty().append(name).append(" ").append(roman);
    }

    /** "1:23", "∞" para infinito. */
    static String effectTime(MobEffectInstance inst) {
        if (inst.isInfiniteDuration()) return "∞";
        return MobEffectUtil.formatDuration(inst, 1f).getString();
    }

    static void effectIcon(GuiGraphics g, MobEffectInstance inst, int x, int y, int size) {
        var sprite = Minecraft.getInstance().getMobEffectTextures().get(inst.getEffect());
        g.blit(x, y, 0, size, size, sprite);
    }

    static void smallText(GuiGraphics g, Font font, String text, float cx, float y, int color) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 200);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.drawString(font, text, -font.width(text) / 2, 0, color, true);
        g.pose().popPose();
    }

    // ---------------------------------------------------------------- HUD

    /** Faixa de equipamento: orbes com a peça e a durabilidade restante embaixo. */
    public static void renderHud(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || p.isSpectator() || !OptionCore.EQUIPMENT_HUD.isEnabled()) return;

        List<ItemStack> items = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.isEmpty()) continue;
            if (true && !s.isDamageableItem()) continue;
            items.add(s);
        }
        if (items.isEmpty()) return;

        int cell = 24;
        int x = width / 2 - items.size() * cell / 2;
        int y = height - 31 - 0;
        // Com a hotbar horizontal, sobe para ficar acima dela.
        if (OptionCore.HOR_HOTBAR.isEnabled()) y -= 26;
        Font font = mc.font;
        for (ItemStack s : items) {
            boolean low = s.isDamageableItem() && s.getMaxDamage() - s.getDamageValue() <= s.getMaxDamage() * 0.1f;
            int tint = low ? 0xFFFF8080 : 0xAACDCDCD;
            SaoHud.tex(g, SaoHud.GUI, x + 2, y, 20, 20, 0, 25, 20, 20, tint);
            g.renderItem(s, x + 4, y + 2);
            g.renderItemDecorations(font, s, x + 4, y + 2, "");
            if (s.isDamageableItem()) smallText(g, font, durabilityText(s), x + 12, y + 21, durabilityColor(s));
            else if (s.getCount() > 1) smallText(g, font, String.valueOf(s.getCount()), x + 12, y + 21, 0xFFFFFFFF);
            x += cell;
        }
    }

    // ---------------------------------------------------------------- menu Perfil

    /** Altura que o painel Status vai precisar. */
    static int statusHeight(LocalPlayer p) {
        return statusHeight(p, true);
    }

    static int statusHeight(LocalPlayer p, boolean withGear) {
        int effects = 0;
        for (MobEffectInstance inst : p.getActiveEffects()) if (inst.showIcon()) effects++;
        int gear = 0;
        for (EquipmentSlot slot : SLOTS) if (!p.getItemBySlot(slot).isEmpty()) gear++;
        return 20 + Math.max(1, effects) * 20 + (withGear ? 18 + Math.max(1, gear) * 20 : 0) + 6;
    }

    /** Painel Status: efeitos ativos (ícone, nome com nível, tempo) e a durabilidade de cada peça. */
    static void renderStatusPanel(GuiGraphics g, Font font, LocalPlayer p, int x, int y, int w, int maxH, float a,
                                  int mouseX, int mouseY) {
        renderStatusPanel(g, font, p, x, y, w, maxH, a, mouseX, mouseY, true);
    }

    /** withGear = false: só os efeitos (no inventário a durabilidade fica embaixo do boneco). */
    static void renderStatusPanel(GuiGraphics g, Font font, LocalPlayer p, int x, int y, int w, int maxH, float a,
                                  int mouseX, int mouseY, boolean withGear) {
        int h = Math.min(maxH, statusHeight(p, withGear));
        g.setColor(1f, 1f, 1f, 0.85f * a);
        g.blit(SaoHud.GUI, x, y, w, h, 0, 46, 199, 69, 256, 256);
        g.setColor(1f, 1f, 1f, 1f);
        g.fill(x, y, x + w, y + 2, SaoTitleScreen.argb(a, 0xFFBA66));
        g.enableScissor(x, y, x + w, y + h);

        int cy = y + 6;
        g.drawString(font, "Efeitos", x + 6, cy, 0xFF303030, false);
        cy += 14;
        List<MobEffectInstance> effects = new ArrayList<>();
        for (MobEffectInstance inst : p.getActiveEffects()) if (inst.showIcon()) effects.add(inst);
        effects.sort((m, n) -> Integer.compare(n.getDuration(), m.getDuration()));
        if (effects.isEmpty()) {
            g.drawString(font, "Nenhum", x + 8, cy + 5, 0xFF909090, false);
            cy += 20;
        }
        ItemStack hovered = ItemStack.EMPTY;
        for (MobEffectInstance inst : effects) {
            g.fill(x + 3, cy, x + w - 3, cy + 19, 0x14000000);
            effectIcon(g, inst, x + 5, cy + 1, 18);
            boolean good = inst.getEffect().getCategory() != MobEffectCategory.HARMFUL;
            String time = effectTime(inst);
            boolean ending = !inst.isInfiniteDuration() && inst.getDuration() < 200;
            int timeColor = ending && (System.currentTimeMillis() / 400) % 2 == 0 ? 0xFFE04040 : 0xFF505050;
            int tw = font.width(time);
            String name = font.plainSubstrByWidth(effectName(inst).getString(), w - 34 - tw - 6);
            g.drawString(font, name, x + 26, cy + 6, good ? 0xFF2E7D32 : 0xFFC62828, false);
            g.drawString(font, time, x + w - 6 - tw, cy + 6, timeColor, false);
            cy += 20;
        }

        if (!withGear) {
            g.disableScissor();
            return;
        }
        cy += 4;
        g.fill(x + 6, cy - 2, x + w - 6, cy - 1, 0x40000000);
        g.drawString(font, "Durabilidade", x + 6, cy + 2, 0xFF303030, false);
        cy += 14;
        boolean any = false;
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack s = p.getItemBySlot(SLOTS[i]);
            if (s.isEmpty()) continue;
            any = true;
            g.fill(x + 3, cy, x + w - 3, cy + 19, 0x14000000);
            g.renderItem(s, x + 5, cy + 1);
            if (mouseX >= x + 3 && mouseX < x + w - 3 && mouseY >= cy && mouseY < cy + 19) hovered = s;
            String right;
            int color;
            if (s.isDamageableItem()) {
                right = durabilityText(s) + "/" + s.getMaxDamage();
                color = durabilityColor(s);
                float pct = 1f - s.getDamageValue() / (float) s.getMaxDamage();
                g.fill(x + 26, cy + 15, x + w - 6, cy + 17, 0x40000000);
                g.fill(x + 26, cy + 15, x + 26 + Math.round((w - 32) * pct), cy + 17, color);
            } else {
                right = s.getCount() > 1 ? "x" + s.getCount() : "";
                color = 0xFF505050;
            }
            int rw = font.width(right);
            String label = font.plainSubstrByWidth(SLOT_NAMES[i], w - 34 - rw - 4);
            g.drawString(font, label, x + 26, cy + 4, 0xFF404040, false);
            // Contorno escuro para o número colorido ler no painel claro.
            g.drawString(font, right, x + w - 6 - rw, cy + 4, color == 0xFF505050 ? color : darker(color), false);
            cy += 20;
        }
        if (!any) g.drawString(font, "Nada equipado", x + 8, cy + 5, 0xFF909090, false);
        g.disableScissor();
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mouseX, mouseY);
    }

    static int gearCount(LocalPlayer p) {
        int n = 0;
        for (EquipmentSlot slot : SLOTS) if (p.getItemBySlot(slot).isDamageableItem()) n++;
        return n;
    }

    /** Lista compacta de durabilidade (13 px por linha), para o painel de equipamento do inventário. */
    static void renderGearCompact(GuiGraphics g, Font font, LocalPlayer p, int x, int y, int w) {
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack s = p.getItemBySlot(SLOTS[i]);
            if (!s.isDamageableItem()) continue;
            String right = durabilityText(s) + "/" + s.getMaxDamage();
            int color = durabilityColor(s);
            int rw = font.width(right);
            g.drawString(font, font.plainSubstrByWidth(SLOT_NAMES[i], w - rw - 4), x, y, 0xFF404040, false);
            g.drawString(font, right, x + w - rw, y, darker(color), false);
            float pct = 1f - s.getDamageValue() / (float) s.getMaxDamage();
            g.fill(x, y + 9, x + w, y + 11, 0x40000000);
            g.fill(x, y + 9, x + Math.round(w * pct), y + 11, color);
            y += 13;
        }
    }

    /** Escurece a cor para texto sobre o painel claro (o verde claro some no branco). */
    private static int darker(int argb) {
        int r = (int) (((argb >> 16) & 0xFF) * 0.7f), gg = (int) (((argb >> 8) & 0xFF) * 0.7f), b = (int) ((argb & 0xFF) * 0.7f);
        return 0xFF000000 | (Mth.clamp(r, 0, 255) << 16) | (Mth.clamp(gg, 0, 255) << 8) | Mth.clamp(b, 0, 255);
    }
}
