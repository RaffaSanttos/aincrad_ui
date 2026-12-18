package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.forge.aincrad.ColonyCompat.Builder;
import be.bluexin.mcui.forge.aincrad.ColonyCompat.Resource;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Construtores da colônia no estilo SAO: à esquerda as cabanas de construtor, à direita a obra
 * atual com a barra de progresso e os materiais (a mesma lista do Resource Scroll do MineColonies).
 * Cada material mostra quanto ainda falta chegar ao construtor e quanto você tem no inventário.
 * A lista se atualiza sozinha enquanto a tela está aberta.
 */
public class SaoBuilderScreen extends Screen {
    private static final int LEFT_W = 130, LIST_W = 250, ROW_H = 20;
    private static final int RED = 0xFFC83030, ORANGE = 0xFFD07A10, GREEN = 0xFF3A9A2A, BLUE = 0xFF2A7AC0;

    private final Screen parent;
    private final long openedAt = System.currentTimeMillis();
    private List<Builder> builders = List.of();
    private BlockPos selected;
    private int scroll, ticks;
    private boolean soundPlayed;
    private int x0, x1, top, panelH, maxH;

    public SaoBuilderScreen(Screen parent) {
        super(Component.literal("Construtores"));
        this.parent = parent;
    }

    private Builder current() {
        for (Builder b : builders) if (b.pos().equals(selected)) return b;
        return builders.isEmpty() ? null : builders.get(0);
    }

    @Override
    protected void init() {
        if (!soundPlayed) {
            soundPlayed = true;
            SaoSounds.ui(SaoSounds.MENU_POPUP, 0.8f);
            builders = ColonyCompat.builders();
            builders.forEach(ColonyCompat::requestUpdate);
        }
        int total = LEFT_W + 8 + LIST_W;
        x0 = Math.max(4, (width - total) / 2);
        x1 = x0 + LEFT_W + 8;
        maxH = Math.min(230, height - 46);
        Builder cur = current();
        if (cur != null) selected = cur.pos();
        // O painel tem a altura da lista (de 3 linhas até o máximo da tela); a coluna dos construtores também conta.
        int rowsH = 44 + Math.max(3, cur == null ? 0 : entries(cur).size()) * ROW_H + 4;
        panelH = Math.min(maxH, Math.max(rowsH, builders.size() * 24 - 4));
        top = Math.max(18, (height - panelH) / 2 - 8);
        ItemStack hut = hutIcon();
        int y = top;
        int i = 0;
        for (Builder b : builders) {
            if (y + 22 > top + maxH) break;
            SaoButton btn = new SaoButton(x0, y, LEFT_W, b.worker(), "", () -> select(b));
            if (hut.isEmpty()) btn.icon("profile");
            else btn.icon(hut);
            btn.setSelected(b.pos().equals(selected));
            if (System.currentTimeMillis() - openedAt < 300) btn.appear(i * 40);
            addRenderableWidget(btn);
            y += 24;
            i++;
        }
        if (cur != null) {
            addRenderableWidget(new SaoButton(x1, top + panelH + 6, LIST_W, "Abrir lista do MineColonies", "",
                    () -> ColonyCompat.openNativeList(cur)).icon("items"));
        }
    }

    private static ItemStack hutIcon() {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("minecolonies", "blockhutbuilder"));
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    private void select(Builder b) {
        selected = b.pos();
        scroll = 0;
        ColonyCompat.requestUpdate(b);
        rebuildWidgets();
    }

    @Override
    public void tick() {
        // Relê a cada segundo: entregas, o que o construtor já usou e o seu inventário mudam com o tempo.
        if (++ticks % 20 == 0) {
            int before = builders.size();
            Builder old = current();
            int oldRows = old == null ? 0 : entries(old).size();
            builders = ColonyCompat.builders();
            Builder now = current();
            if (builders.size() != before || (now == null ? 0 : entries(now).size()) != oldRows) rebuildWidgets();
        }
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float a = Mth.clamp((System.currentTimeMillis() - openedAt) / 200f, 0f, 1f);
        g.fillGradient(0, 0, width, height, SaoTitleScreen.argb(a * 0.45f, 0x000000), SaoTitleScreen.argb(a * 0.65f, 0x000814));

        ItemStack hovered = ItemStack.EMPTY;
        Builder b = current();
        if (builders.isEmpty()) {
            panel(g, x1, top, LIST_W, 60, a, "Construtores");
            g.drawString(font, "Nenhum construtor na colônia.", x1 + 8, top + 24, SaoTitleScreen.argb(a, 0x606060), false);
            g.drawString(font, "Construa a Cabana do Construtor.", x1 + 8, top + 36, SaoTitleScreen.argb(a, 0x808080), false);
        } else if (b != null) {
            hovered = renderBuilder(g, b, mouseX, mouseY, a);
        }
        super.render(g, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mouseX, mouseY);
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h, float a, String title) {
        g.setColor(1f, 1f, 1f, 0.85f * a);
        g.blit(SaoHud.GUI, x, y, w, h, 0, 46, 199, 69, 256, 256);
        g.setColor(1f, 1f, 1f, 1f);
        g.fill(x, y, x + w, y + 2, SaoTitleScreen.argb(a, 0xFFBA66));
        g.drawString(font, font.plainSubstrByWidth(title, w - 12), x + 6, y + 6, SaoTitleScreen.argb(a, 0x303030), false);
    }

    private int listTop() {
        return top + 44;
    }

    private int visibleRows() {
        return Math.max(1, (top + panelH - 4 - listTop()) / ROW_H);
    }

    /**
     * As linhas da lista: um String é o cabeçalho de uma etapa, um Resource é um material.
     * Sem etapas conhecidas (servidor multiplayer), a lista da obra inteira, sem cabeçalhos.
     */
    private static List<Object> entries(Builder b) {
        List<Object> out = new java.util.ArrayList<>();
        if (b.stageList() == null) {
            out.addAll(b.resources());
            return out;
        }
        for (ColonyCompat.Stage st : b.stageList()) {
            out.add(st.number() == 0 ? "Outros" : "Etapa " + st.number() + (st.current() ? " (atual)" : ""));
            out.addAll(st.resources());
        }
        return out;
    }

    private ItemStack renderBuilder(GuiGraphics g, Builder b, int mx, int my, float a) {
        panel(g, x1, top, LIST_W, panelH, a, b.order() == null ? "Sem obra no momento" : b.order());

        // Progresso da obra e etapa.
        int barX = x1 + 6, barW = LIST_W - 12, barY = top + 20;
        g.fill(barX, barY, barX + barW, barY + 4, SaoTitleScreen.argb(a, 0x303030));
        g.fill(barX, barY, barX + barW * Mth.clamp(b.progress(), 0, 100) / 100, barY + 4, SaoTitleScreen.argb(a, 0xFFBA66));
        String info = b.order() == null ? "O construtor está livre" : b.progress() + "%"
                + (b.stages() > 0 ? "  ·  etapa " + Math.min(b.stage() + 1, b.stages()) + "/" + b.stages() : "");
        g.drawString(font, info, barX, barY + 7, SaoTitleScreen.argb(a, 0x606060), false);

        List<Object> rows = entries(b);
        // "faltam" conta a etapa atual quando há etapas; senão, a obra inteira.
        List<Resource> counted = b.stageList() == null ? b.resources() : b.stageList().get(0).resources();
        int missing = 0;
        for (Resource r : counted) if (r.missing() > 0) missing++;
        String count = missing == 0 ? (rows.isEmpty() ? "" : b.stageList() == null ? "tudo entregue" : "etapa atual completa")
                : "faltam " + missing + (b.stageList() == null ? "" : " nesta etapa");
        g.drawString(font, count, x1 + LIST_W - 6 - font.width(count), barY + 7, missing == 0 ? GREEN : RED, false);

        int vis = visibleRows();
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - vis));
        int y = listTop();
        if (rows.isEmpty()) {
            // A lista chega no mesmo pacote que a obra: vazia é porque não falta nada para ela.
            String t = b.order() == null ? "Nada para entregar" : "Nada faltando para a obra";
            String t2 = b.order() == null ? "" : "O construtor já tem os materiais.";
            g.drawString(font, t, x1 + LIST_W / 2 - font.width(t) / 2, y + 14, SaoTitleScreen.argb(a, GREEN & 0xFFFFFF), false);
            g.drawString(font, t2, x1 + LIST_W / 2 - font.width(t2) / 2, y + 26, SaoTitleScreen.argb(a, 0x909090), false);
            return ItemStack.EMPTY;
        }
        ItemStack hovered = ItemStack.EMPTY;
        int right = x1 + LIST_W - 8;
        for (int i = scroll; i < Math.min(rows.size(), scroll + vis); i++) {
            if (rows.get(i) instanceof String header) {
                int done = 0, total = 0;
                for (int j = i + 1; j < rows.size() && rows.get(j) instanceof Resource r2; j++) {
                    total++;
                    if (r2.missing() == 0) done++;
                }
                boolean current = header.endsWith("(atual)");
                g.fill(x1 + 3, y + ROW_H - 3, x1 + LIST_W - 6, y + ROW_H - 2, SaoTitleScreen.argb(a, current ? 0xFFBA66 : 0xA0A0A0));
                g.drawString(font, header, x1 + 6, y + 8, SaoTitleScreen.argb(a, current ? 0xB37400 : 0x505050), false);
                String sum = done + "/" + total + " prontos";
                g.drawString(font, sum, x1 + LIST_W - 8 - font.width(sum), y + 8, SaoTitleScreen.argb(a, 0x808080), false);
                y += ROW_H;
                continue;
            }
            Resource r = (Resource) rows.get(i);
            boolean hover = mx >= x1 + 3 && mx < x1 + LIST_W - 6 && my >= y && my < y + ROW_H - 1;
            g.fill(x1 + 3, y, x1 + LIST_W - 6, y + ROW_H - 1, hover ? 0x40FFBA66 : 0x14000000);

            int need = r.missing();
            int color;
            String status;
            if (need == 0) {
                color = r.delivering() > 0 && r.available() < r.needed() ? BLUE : GREEN;
                status = color == BLUE ? "a caminho" : "ok";
            } else if (r.player() >= need) {
                color = GREEN;
                status = "você tem";
            } else if (r.player() > 0) {
                color = ORANGE;
                status = "você tem " + r.player();
            } else {
                color = RED;
                status = "falta";
            }
            g.fill(x1 + 3, y, x1 + 5, y + ROW_H - 1, color);
            g.renderItem(r.stack(), x1 + 7, y + 1);

            String amount = need > 0 ? need + "/" + r.needed() : String.valueOf(r.needed());
            int amountW = font.width(amount);
            int statusW = font.width(status);
            String name = font.plainSubstrByWidth(r.stack().getHoverName().getString(), right - amountW - statusW - 10 - (x1 + 26));
            g.drawString(font, name, x1 + 26, y + 6, need == 0 ? 0xFF707070 : 0xFF202020, false);
            g.drawString(font, amount, right - amountW, y + 6, need == 0 ? 0xFF808080 : 0xFF303030, false);
            g.drawString(font, status, right - amountW - 6 - statusW, y + 6, color, false);
            if (hover) hovered = r.stack();
            if (b.stageList() != null && !isCurrent(rows, i) && need > 0) {
                // Etapas futuras: o construtor ainda não pediu; fica mais claro para não confundir com o urgente.
                g.fill(x1 + 3, y, x1 + LIST_W - 6, y + ROW_H - 1, 0x30FFFFFF);
            }
            y += ROW_H;
        }
        if (rows.size() > vis) {
            int trackH = vis * ROW_H;
            int barH = Math.max(10, trackH * vis / rows.size());
            int sy = listTop() + (trackH - barH) * scroll / Math.max(1, rows.size() - vis);
            g.fill(x1 + LIST_W - 4, listTop(), x1 + LIST_W - 2, listTop() + trackH, 0x30000000);
            g.fill(x1 + LIST_W - 4, sy, x1 + LIST_W - 2, sy + barH, 0xC0FFBA66);
        }
        return hovered;
    }

    /** A linha i está na etapa atual (o cabeçalho acima dela termina em "(atual)")? */
    private static boolean isCurrent(List<Object> rows, int i) {
        for (int j = i; j >= 0; j--) if (rows.get(j) instanceof String h) return h.endsWith("(atual)");
        return true;
    }

    // ---------------------------------------------------------------- entrada

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (mx >= x1 && mx < x1 + LIST_W) {
            scroll -= (int) Math.signum(delta);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_PAGE_DOWN) { scroll += visibleRows(); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_UP) { scroll -= visibleRows(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        SaoSounds.ui(SaoSounds.DIALOG_CLOSE, 0.8f);
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
