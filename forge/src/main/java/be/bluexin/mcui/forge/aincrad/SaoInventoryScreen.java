package be.bluexin.mcui.forge.aincrad;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.common.ToolActions;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Inventário do SAO (InventoryGui / ContainerElements do original), no lugar do inventário
 * normal (tecla E). À esquerda o equipamento em volta do jogador; no meio as categorias;
 * à direita a lista de itens. Clicar num item abre um popup com Equipar / Hotbar / Mão
 * secundária / Descartar.
 *
 * Tudo usa os cliques de slot normais do Minecraft (os mesmos do inventário vanilla), então
 * funciona em qualquer servidor sem nada instalado lá.
 */
public class SaoInventoryScreen extends Screen {
    /** true: o próximo inventário que abrir é o do Minecraft (para crafting e livro de receitas). */
    public static boolean vanillaOnce;

    public enum Filter {
        ALL("Todos", "items", ItemStack.EMPTY),
        ARMOR("Armaduras", null, new ItemStack(Items.IRON_CHESTPLATE)),
        WEAPONS("Armas", null, new ItemStack(Items.IRON_SWORD)),
        TOOLS("Ferramentas", null, new ItemStack(Items.IRON_PICKAXE)),
        CONSUMABLES("Consumíveis", null, new ItemStack(Items.APPLE)),
        BLOCKS("Blocos", null, new ItemStack(Items.GRASS_BLOCK)),
        MATERIALS("Materiais", null, new ItemStack(Items.IRON_INGOT));

        final String label, icon;
        final ItemStack item;

        Filter(String label, String icon, ItemStack item) {
            this.label = label;
            this.icon = icon;
            this.item = item;
        }

        boolean test(ItemStack s) {
            return this == ALL || categoryOf(s) == this;
        }
    }

    /** Um item da lista: o slot do inventário (Inventory) e o slot do menu (InventoryMenu). */
    private record Row(int invSlot, int menuSlot, ItemStack stack) {}

    private static final int EQUIP_W = 120, CAT_W = 120, LIST_W = 170, ROW_H = 20, STATUS_W = 150;
    private static final int OFFHAND_MENU_SLOT = InventoryMenu.SHIELD_SLOT; // 45
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private final Screen parent;
    private Filter filter;
    /** Tela larga: o painel Status fica fixo à esquerda. Estreita: vira a aba "Status". */
    private boolean statusSide, showStatus;
    private int xs;
    private int scroll;
    private int x0, x1, x2, top, panelH;
    private final long openedAt = System.currentTimeMillis();
    private boolean soundPlayed;

    public SaoInventoryScreen(Screen parent, Filter filter) {
        super(Component.literal("Inventário"));
        this.parent = parent;
        this.filter = filter;
    }

    // ---------------------------------------------------------------- categorias

    static Filter categoryOf(ItemStack s) {
        EquipmentSlot slot = LivingEntity.getEquipmentSlotForItem(s);
        if (slot.getType() == EquipmentSlot.Type.ARMOR || s.canPerformAction(ToolActions.SHIELD_BLOCK)) return Filter.ARMOR;
        if (s.getItem() instanceof SwordItem || s.getItem() instanceof ProjectileWeaponItem || s.getItem() instanceof TridentItem)
            return Filter.WEAPONS;
        if (s.getItem() instanceof TieredItem || s.getItem() instanceof ShearsItem || s.getItem() instanceof FishingRodItem
                || s.getItem() instanceof FlintAndSteelItem) return Filter.TOOLS;
        // Armas de outros mods (Epic Fight etc.): qualquer coisa que dá dano na mão.
        if (s.getAttributeModifiers(EquipmentSlot.MAINHAND).containsKey(Attributes.ATTACK_DAMAGE)) return Filter.WEAPONS;
        if (s.isEdible() || s.getItem() instanceof PotionItem || s.getUseAnimation() == UseAnim.DRINK
                || s.getUseAnimation() == UseAnim.EAT) return Filter.CONSUMABLES;
        if (s.getItem() instanceof BlockItem) return Filter.BLOCKS;
        return Filter.MATERIALS;
    }

    private List<Row> rows(Filter f) {
        LocalPlayer p = minecraft.player;
        List<Row> list = new ArrayList<>();
        var inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (!s.isEmpty() && f.test(s)) list.add(new Row(i, i < 9 ? InventoryMenu.USE_ROW_SLOT_START + i : i, s));
        }
        ItemStack off = inv.offhand.get(0);
        if (!off.isEmpty() && f.test(off)) list.add(new Row(40, OFFHAND_MENU_SLOT, off));
        return list;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        if (!soundPlayed) {
            soundPlayed = true;
            SaoSounds.ui(SaoSounds.MENU_POPUP, 0.8f);
        }
        int total = EQUIP_W + 10 + CAT_W + 8 + LIST_W;
        statusSide = width - 26 - 8 >= total + STATUS_W + 10;
        if (statusSide) showStatus = false;
        int extra = statusSide ? STATUS_W + 10 : 0;
        int start = Math.max(4, (width - 26 - total - extra) / 2); // 26: espaço da hotbar vertical do HUD
        xs = start;
        x0 = start + extra;
        x1 = x0 + EQUIP_W + 10;
        x2 = x1 + CAT_W + 8;
        panelH = Math.min(210, height - 46);
        top = Math.max(18, (height - panelH) / 2 - 8);

        int y = top;
        int i = 0;
        for (Filter f : Filter.values()) {
            int count = rows(f).size();
            SaoButton b = new SaoButton(x1, y, CAT_W, f.label + " (" + count + ")", "", () -> setFilter(f));
            if (f.icon != null) b.icon(f.icon);
            else b.icon(f.item);
            b.setSelected(f == filter && !showStatus);
            if (System.currentTimeMillis() - openedAt < 300) b.appear(i * 40);
            addRenderableWidget(b);
            y += 24;
            i++;
        }
        if (!statusSide) {
            SaoButton b = new SaoButton(x1, y, CAT_W, "Status", "", this::toggleStatus).icon("profile");
            b.setSelected(showStatus);
            if (System.currentTimeMillis() - openedAt < 300) b.appear(i * 40);
            addRenderableWidget(b);
        }
        addRenderableWidget(new SaoButton(x2, top + panelH + 6, LIST_W, "Inventário do Minecraft", "",
                this::openVanilla).icon("crafting"));
    }

    private void toggleStatus() {
        showStatus = !showStatus;
        rebuildWidgets();
    }

    private void setFilter(Filter f) {
        filter = f;
        showStatus = false;
        scroll = 0;
        rebuildWidgets();
    }

    private void openVanilla() {
        vanillaOnce = true;
        minecraft.setScreen(new InventoryScreen(minecraft.player));
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        LocalPlayer p = minecraft.player;
        if (p == null) return;
        float fade = Mth.clamp((System.currentTimeMillis() - openedAt) / 200f, 0f, 1f);
        g.fillGradient(0, 0, width, height, SaoTitleScreen.argb(fade * 0.45f, 0x000000), SaoTitleScreen.argb(fade * 0.65f, 0x000814));

        ItemStack hovered = ItemStack.EMPTY;
        hovered = renderEquipment(g, p, mouseX, mouseY, fade, hovered);
        if (statusSide) {
            SaoEquipment.renderStatusPanel(g, font, p, xs, top, STATUS_W, panelH, fade, mouseX, mouseY, false);
        }
        if (showStatus) {
            SaoEquipment.renderStatusPanel(g, font, p, x2, top, LIST_W, panelH, fade, mouseX, mouseY, false);
        } else {
            hovered = renderList(g, mouseX, mouseY, fade, hovered);
        }

        super.render(g, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mouseX, mouseY);
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h, float a, String title) {
        g.setColor(1f, 1f, 1f, 0.85f * a);
        g.blit(SaoHud.GUI, x, y, w, h, 0, 46, 199, 69, 256, 256);
        g.setColor(1f, 1f, 1f, 1f);
        g.fill(x, y, x + w, y + 2, SaoTitleScreen.argb(a, 0xFFBA66));
        g.drawString(font, title, x + 6, y + 6, SaoTitleScreen.argb(a, 0x303030), false);
    }

    /** Equipamento em volta do modelo do jogador. */
    private ItemStack renderEquipment(GuiGraphics g, LocalPlayer p, int mx, int my, float a, ItemStack hovered) {
        panel(g, x0, top, EQUIP_W, panelH, a, "Equipamento");
        // Saldo do Aincrad Market, se instalado, no canto do título.
        if (MarketCompat.shown()) {
            // Cabe na linha do título? Senão vai numa aba em cima do painel, alinhada à direita.
            String col = MarketCompat.formatted();
            int colW = font.width(col);
            if (6 + font.width("Equipamento") + 8 + colW + 6 <= EQUIP_W) {
                g.drawString(font, col, x0 + EQUIP_W - 6 - colW, top + 6, SaoTitleScreen.argb(a, 0xB37400), false);
            } else {
                int tx = x0 + EQUIP_W - colW - 12, ty = top - 14;
                g.fill(tx, ty, x0 + EQUIP_W, top - 1, SaoTitleScreen.argb(a * 0.85f, 0xF0F0F0));
                g.fill(tx, ty, x0 + EQUIP_W, ty + 1, SaoTitleScreen.argb(a, 0xFFBA66));
                g.drawString(font, col, tx + 6, ty + 3, SaoTitleScreen.argb(a, 0xB37400), false);
            }
        }
        // Durabilidade embaixo do boneco; o boneco usa o espaço que sobra.
        int gear = SaoEquipment.gearCount(p);
        int listTop = top + panelH - 6 - gear * 13;
        if (gear > 0) {
            g.fill(x0 + 6, listTop - 4, x0 + EQUIP_W - 6, listTop - 3, 0x40000000);
            SaoEquipment.renderGearCompact(g, font, p, x0 + 6, listTop, EQUIP_W - 12);
        }
        int modelBottom = (gear > 0 ? listTop - 8 : top + panelH - 14);
        int scale = Math.max(16, Math.min(48, (modelBottom - top - 30) * 10 / 19));
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x0 + EQUIP_W / 2, modelBottom, scale,
                (float) (x0 + EQUIP_W / 2) - mx, (float) (modelBottom - scale * 1.6f) - my, p);

        for (int i = 0; i < ARMOR.length; i++) {
            ItemStack s = p.getItemBySlot(ARMOR[i]);
            hovered = orb(g, x0 + 5, top + 20 + i * 26, s, mx, my, hovered);
        }
        hovered = orb(g, x0 + EQUIP_W - 25, top + 20, p.getMainHandItem(), mx, my, hovered);
        hovered = orb(g, x0 + EQUIP_W - 25, top + 46, p.getOffhandItem(), mx, my, hovered);
        g.drawString(font, "Mão", x0 + EQUIP_W - 25 - font.width("Mão") - 2, top + 26, SaoTitleScreen.argb(a, 0x707070), false);
        g.drawString(font, "Sec.", x0 + EQUIP_W - 25 - font.width("Sec.") - 2, top + 52, SaoTitleScreen.argb(a, 0x707070), false);
        return hovered;
    }

    private ItemStack orb(GuiGraphics g, int x, int y, ItemStack s, int mx, int my, ItemStack hovered) {
        boolean hover = mx >= x && mx < x + 20 && my >= y && my < y + 20;
        if (hover) g.setColor(1f, 0.73f, 0.40f, 1f);
        else g.setColor(s.isEmpty() ? 0.6f : 0.85f, s.isEmpty() ? 0.6f : 0.85f, s.isEmpty() ? 0.6f : 0.85f, 1f);
        g.blit(SaoHud.GUI, x, y, 20, 20, 0, 25, 20, 20, 256, 256);
        g.setColor(1f, 1f, 1f, 1f);
        if (!s.isEmpty()) {
            g.renderItem(s, x + 2, y + 2);
            g.renderItemDecorations(font, s, x + 2, y + 2);
            if (hover) return s;
        }
        return hovered;
    }

    private int visibleRows() {
        return Math.max(1, (panelH - 22) / ROW_H);
    }

    private ItemStack renderList(GuiGraphics g, int mx, int my, float a, ItemStack hovered) {
        List<Row> rows = rows(filter);
        panel(g, x2, top, LIST_W, panelH, a, filter.label);
        String countText = rows.size() + (rows.size() == 1 ? " item" : " itens");
        g.drawString(font, countText, x2 + LIST_W - 6 - font.width(countText), top + 6, SaoTitleScreen.argb(a, 0x808080), false);

        int vis = visibleRows();
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - vis));
        int selected = minecraft.player.getInventory().selected;
        int y = top + 18;
        if (rows.isEmpty()) {
            g.drawString(font, "Vazio", x2 + LIST_W / 2 - font.width("Vazio") / 2, y + 20, SaoTitleScreen.argb(a, 0x909090), false);
        }
        for (int i = scroll; i < Math.min(rows.size(), scroll + vis); i++) {
            Row r = rows.get(i);
            boolean hover = mx >= x2 + 3 && mx < x2 + LIST_W - 6 && my >= y && my < y + ROW_H - 1;
            g.fill(x2 + 3, y, x2 + LIST_W - 6, y + ROW_H - 1, hover ? 0x40FFBA66 : 0x14000000);
            if (hover) {
                g.fill(x2 + 3, y, x2 + 5, y + ROW_H - 1, 0xFFFFBA66);
                hovered = r.stack();
            }
            g.renderItem(r.stack(), x2 + 6, y + 1);

            String tag = "";
            int tagColor = 0xFFB07020;
            if (r.invSlot() < 9) tag = (r.invSlot() == selected ? "◆" : "") + (r.invSlot() + 1);
            else if (r.invSlot() == 40) { tag = "Sec."; tagColor = 0xFF3080A0; }
            String count = r.stack().getCount() > 1 ? "x" + r.stack().getCount() : "";
            int right = x2 + LIST_W - 10;
            int nameMax = right - (x2 + 26) - font.width(count) - font.width(tag) - 8;
            String name = font.plainSubstrByWidth(r.stack().getHoverName().getString(), Math.max(10, nameMax));
            g.drawString(font, name, x2 + 26, y + 6, 0xFF202020, false);
            g.drawString(font, count, right - font.width(count), y + 6, 0xFF606060, false);
            if (!tag.isEmpty()) g.drawString(font, tag, right - font.width(count) - 4 - font.width(tag), y + 6, tagColor, false);
            if (r.stack().isDamageableItem() && r.stack().isDamaged()) {
                int bw = 14, bx = x2 + 7;
                g.fill(bx, y + 16, bx + bw, y + 17, 0xFF000000);
                g.fill(bx, y + 16, bx + Math.round(bw * (1f - r.stack().getDamageValue() / (float) r.stack().getMaxDamage())), y + 17,
                        0xFF000000 | r.stack().getBarColor());
            }
            y += ROW_H;
        }
        // Barra de rolagem.
        if (rows.size() > vis) {
            int trackH = vis * ROW_H;
            int barH = Math.max(10, trackH * vis / rows.size());
            int barY = top + 18 + (trackH - barH) * scroll / Math.max(1, rows.size() - vis);
            g.fill(x2 + LIST_W - 4, top + 18, x2 + LIST_W - 2, top + 18 + trackH, 0x30000000);
            g.fill(x2 + LIST_W - 4, barY, x2 + LIST_W - 2, barY + barH, 0xC0FFBA66);
        }
        return hovered;
    }

    // ---------------------------------------------------------------- entrada

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        LocalPlayer p = minecraft.player;
        if (p == null || button != 0) return false;

        // Equipamento
        for (int i = 0; i < ARMOR.length; i++) {
            int x = x0 + 5, y = top + 20 + i * 26;
            if (in(mx, my, x, y, 20, 20)) {
                ItemStack s = p.getItemBySlot(ARMOR[i]);
                if (!s.isEmpty()) equippedPopup(s, armorMenuSlot(ARMOR[i]));
                return true;
            }
        }
        if (in(mx, my, x0 + EQUIP_W - 25, top + 20, 20, 20)) {
            int sel = p.getInventory().selected;
            ItemStack s = p.getMainHandItem();
            if (!s.isEmpty()) itemPopup(new Row(sel, InventoryMenu.USE_ROW_SLOT_START + sel, s));
            return true;
        }
        if (in(mx, my, x0 + EQUIP_W - 25, top + 46, 20, 20)) {
            ItemStack s = p.getOffhandItem();
            if (!s.isEmpty()) itemPopup(new Row(40, OFFHAND_MENU_SLOT, s));
            return true;
        }

        // Lista
        if (showStatus) return false;
        List<Row> rows = rows(filter);
        int y = top + 18;
        for (int i = scroll; i < Math.min(rows.size(), scroll + visibleRows()); i++) {
            if (in(mx, my, x2 + 3, y, LIST_W - 9, ROW_H - 1)) {
                SaoSounds.ui(SaoSounds.CONFIRM, 0.8f);
                itemPopup(rows.get(i));
                return true;
            }
            y += ROW_H;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (in(mx, my, x2, top, LIST_W, panelH)) {
            scroll -= (int) Math.signum(delta);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN) { scroll += visibleRows(); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_UP) { scroll -= visibleRows(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------------------------------------------------------------- popups e ações

    private List<Component> describe(ItemStack s) {
        List<Component> lines = new ArrayList<>(s.getTooltipLines(minecraft.player,
                minecraft.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL));
        if (!lines.isEmpty()) lines.remove(0); // o nome já está no título
        lines.removeIf(c -> c.getString().isBlank());
        if (lines.isEmpty()) lines.add(Component.literal(categoryOf(s).label).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private String title(ItemStack s) {
        return s.getHoverName().getString() + (s.getCount() > 1 ? "  x" + s.getCount() : "");
    }

    private void itemPopup(Row r) {
        ItemStack s = r.stack();
        SaoPopup popup = new SaoPopup(this, title(s), s, describe(s));
        EquipmentSlot equip = LivingEntity.getEquipmentSlotForItem(s);
        if (equip.getType() == EquipmentSlot.Type.ARMOR) {
            popup.option("Equipar", "equipment", () -> equipArmor(r.menuSlot(), armorMenuSlot(equip)));
        }
        if (r.invSlot() < 9) {
            if (r.invSlot() != minecraft.player.getInventory().selected) {
                popup.option("Segurar na mão", "confirm", () -> minecraft.player.getInventory().selected = r.invSlot());
            }
        } else {
            popup.option("Colocar na hotbar", "items", () -> hotbarPopup(r));
        }
        if (r.invSlot() != 40) {
            popup.option("Mão secundária", "accessory", () -> click(r.menuSlot(), 40, ClickType.SWAP));
        } else {
            popup.option("Guardar", "items", () -> click(r.menuSlot(), 0, ClickType.QUICK_MOVE));
        }
        popup.option("Descartar", "logout", () -> discardPopup(r.menuSlot(), s));
        popup.option("Cancelar", "cancel", null);
        popup.open();
    }

    private void equippedPopup(ItemStack s, int menuSlot) {
        new SaoPopup(this, title(s), s, describe(s))
                .option("Desequipar", "armor", () -> click(menuSlot, 0, ClickType.QUICK_MOVE))
                .option("Descartar", "logout", () -> discardPopup(menuSlot, s))
                .option("Cancelar", "cancel", null)
                .open();
    }

    private void hotbarPopup(Row r) {
        var inv = minecraft.player.getInventory();
        SaoPopup popup = new SaoPopup(this, "Escolha o slot da hotbar", r.stack(), List.of());
        for (int i = 0; i < 9; i++) {
            final int slot = i;
            ItemStack there = inv.items.get(i);
            String label = (i + 1) + "  " + (there.isEmpty() ? "(vazio)" : there.getHoverName().getString());
            popup.option(label, there, () -> click(r.menuSlot(), slot, ClickType.SWAP));
        }
        popup.open();
    }

    private void discardPopup(int menuSlot, ItemStack s) {
        new SaoPopup(this, title(s), s, List.of(Component.literal("Tem certeza que quer descartar este item?")))
                .option("Descartar", "logout", () -> click(menuSlot, 1, ClickType.THROW))
                .option("Cancelar", "cancel", null)
                .open();
    }

    private static int armorMenuSlot(EquipmentSlot slot) {
        return InventoryMenu.ARMOR_SLOT_START + (3 - slot.getIndex()); // cabeça = 5 ... pés = 8
    }

    /** Troca o item com o slot de armadura: pega, coloca (troca) e devolve o antigo. */
    private void equipArmor(int fromSlot, int armorSlot) {
        slotClick(fromSlot, 0, ClickType.PICKUP);
        slotClick(armorSlot, 0, ClickType.PICKUP);
        slotClick(fromSlot, 0, ClickType.PICKUP);
        // Se algo ficou na mão do cursor (não deveria), devolve para o inventário.
        if (!minecraft.player.inventoryMenu.getCarried().isEmpty()) slotClick(fromSlot, 0, ClickType.PICKUP);
        SaoSounds.ui(SaoSounds.CONFIRM, 0.6f);
        rebuildWidgets();
    }

    private void slotClick(int menuSlot, int button, ClickType type) {
        LocalPlayer p = minecraft.player;
        if (p == null || minecraft.gameMode == null) return;
        minecraft.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, menuSlot, button, type, p);
    }

    private void click(int menuSlot, int button, ClickType type) {
        slotClick(menuSlot, button, type);
        SaoSounds.ui(SaoSounds.CONFIRM, 0.6f);
        rebuildWidgets(); // atualiza as contagens das categorias
    }

    @Override
    public void onClose() {
        LocalPlayer p = minecraft.player;
        if (p != null && !p.inventoryMenu.getCarried().isEmpty()) p.closeContainer();
        SaoSounds.ui(SaoSounds.DIALOG_CLOSE, 0.7f);
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
