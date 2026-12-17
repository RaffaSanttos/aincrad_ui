package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Avisos no estilo SAO (CraftingAlert / NotificationAlert do original): painéis que entram
 * pela esquerda com o item obtido, o item craftado ou o LEVEL UP, com os sons do SAO.
 */
public final class SaoNotifications {
    private static final ResourceLocation GUI = new ResourceLocation("saoui", "textures/sao/gui.png");
    private static final long SHOW_NANOS = 3_500_000_000L;
    private static final long SLIDE_NANOS = 200_000_000L;
    private static final long MERGE_NANOS = 2_000_000_000L;
    private static final int MAX_VISIBLE = 5;
    private static final int W = 150, H = 22;

    private static final int ACCENT_ITEM = 0x93F43E;
    private static final int ACCENT_CRAFT = 0x2ADDF5;
    private static final int ACCENT_LEVEL = 0xFFBA66;
    private static final int ACCENT_COL = 0xF5C24A;

    private static final class Popup {
        final ItemStack icon;
        final Item key;
        final int accent;
        String title;
        Component subtitle;
        int count;
        long created, refreshed;

        Popup(ItemStack icon, Item key, int accent) {
            this.icon = icon;
            this.key = key;
            this.accent = accent;
            this.created = this.refreshed = System.nanoTime();
        }
    }

    private static final List<Popup> POPUPS = new ArrayList<>();
    private static Map<Item, Integer> lastCounts;
    private static int lastLevel = -1;
    private static long lastCol = -1;
    /** Ao entrar no mundo o saldo chega do servidor: não avisar nos primeiros segundos. */
    private static int colWarmup;
    private static long lastSound;

    private SaoNotifications() {}

    // ---------------------------------------------------------------- gatilhos

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !OptionCore.NOTIFICATIONS_ON.isEnabled()) {
            lastCounts = null;
            lastLevel = -1;
            lastCol = -1;
            return;
        }

        // LEVEL UP
        int level = be.bluexin.mcui.themes.miniscript.LevelSource.level(player);
        if (lastLevel >= 0 && level > lastLevel && OptionCore.NOTIFY_LEVEL.isEnabled() && !player.isCreative()) {
            Popup p = new Popup(ItemStack.EMPTY, null, ACCENT_LEVEL);
            p.title = "LEVEL UP!";
            p.subtitle = Component.literal("LV " + lastLevel + "  →  LV " + level);
            add(p);
            SaoSounds.ui(SaoSounds.MENU_POPUP, 1f);
        }
        lastLevel = level;

        // Saldo em Col (Aincrad Market): avisa quanto entrou ou saiu.
        if (MarketCompat.shown()) {
            long col = MarketCompat.balance();
            if (lastCol < 0) colWarmup = 60;
            if (colWarmup > 0) colWarmup--;
            else if (col != lastCol && OptionCore.NOTIFY_COL.isEnabled()) colChanged(col - lastCol, col);
            lastCol = col;
        }

        // Itens obtidos: compara o inventário com o tick anterior. Com uma tela aberta
        // (baú, crafting) só refaz a base, para não avisar itens movidos de lugar.
        if (!OptionCore.NOTIFY_PICKUP.isEnabled() || player.isCreative() || mc.screen != null) {
            lastCounts = null;
            return;
        }
        Map<Item, Integer> counts = new HashMap<>();
        Map<Item, ItemStack> samples = new HashMap<>();
        for (ItemStack stack : player.getInventory().items) count(stack, counts, samples);
        for (ItemStack stack : player.getInventory().offhand) count(stack, counts, samples);
        if (lastCounts != null) {
            for (Map.Entry<Item, Integer> e : counts.entrySet()) {
                int gained = e.getValue() - lastCounts.getOrDefault(e.getKey(), 0);
                if (gained > 0) itemObtained(samples.get(e.getKey()), gained, ACCENT_ITEM, false);
            }
        }
        lastCounts = counts;
    }

    private static void count(ItemStack stack, Map<Item, Integer> counts, Map<Item, ItemStack> samples) {
        if (stack.isEmpty()) return;
        counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        samples.putIfAbsent(stack.getItem(), stack);
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player || !OptionCore.NOTIFICATIONS_ON.isEnabled() || !OptionCore.NOTIFY_CRAFT.isEnabled()) return;
        ItemStack stack = event.getCrafting();
        if (stack.isEmpty()) return;
        itemObtained(stack, stack.getCount(), ACCENT_CRAFT, true);
    }

    private static void itemObtained(ItemStack sample, int amount, int accent, boolean crafted) {
        long now = System.nanoTime();
        for (Popup p : POPUPS) {
            if (p.key == sample.getItem() && p.accent == accent && now - p.refreshed < MERGE_NANOS) {
                p.count += amount;
                p.refreshed = now;
                p.title = (crafted ? "Craftado" : "Obtido") + "  x" + p.count;
                return;
            }
        }
        Popup p = new Popup(sample.copyWithCount(1), sample.getItem(), accent);
        p.count = amount;
        p.title = (crafted ? "Craftado" : "Obtido") + "  x" + amount;
        p.subtitle = sample.getHoverName();
        add(p);
        if (now - lastSound > 250_000_000L) {
            lastSound = now;
            SaoSounds.ui(crafted ? SaoSounds.CONFIRM : SaoSounds.MESSAGE, 0.6f);
        }
    }

    private static void colChanged(long delta, long balance) {
        long now = System.nanoTime();
        for (Popup p : POPUPS) {
            if (p.accent == ACCENT_COL && now - p.refreshed < MERGE_NANOS && Long.signum(p.count) == Long.signum(delta)) {
                p.count += (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, delta));
                p.refreshed = now;
                p.title = (p.count > 0 ? "+" : "") + MarketCompat.format(p.count);
                p.subtitle = Component.literal("Saldo: " + MarketCompat.format(balance));
                return;
            }
        }
        Popup p = new Popup(new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET), null, ACCENT_COL);
        p.count = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, delta));
        p.title = (delta > 0 ? "+" : "") + MarketCompat.format(delta);
        p.subtitle = Component.literal("Saldo: " + MarketCompat.format(balance));
        add(p);
    }

    private static void add(Popup p) {
        POPUPS.add(0, p);
        while (POPUPS.size() > 12) POPUPS.remove(POPUPS.size() - 1);
    }

    // ---------------------------------------------------------------- desenho

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (POPUPS.isEmpty() || mc.options.hideGui) return;
        Font font = mc.font;
        long now = System.nanoTime();
        int baseY = height / 2 - 20;
        int shown = 0;

        Iterator<Popup> it = POPUPS.iterator();
        while (it.hasNext()) {
            Popup p = it.next();
            long age = now - p.refreshed;
            if (age > SHOW_NANOS) { it.remove(); continue; }
            if (shown >= MAX_VISIBLE) continue;

            float in = Mth.clamp((now - p.created) / (float) SLIDE_NANOS, 0f, 1f);
            float out = Mth.clamp((SHOW_NANOS - age) / (float) SLIDE_NANOS, 0f, 1f);
            float t = Math.min(in, out);
            float ease = 1f - (1f - t) * (1f - t);
            int x = (int) (-W + (W + 4) * ease);
            int y = baseY + shown * (H + 3);
            int a = (int) (t * 255) << 24;

            // Painel claro do SAO com uma faixa colorida à esquerda.
            g.setColor(1f, 1f, 1f, 0.9f * t);
            g.blit(GUI, x, y, W, H, 0, 46, 199, 69, 256, 256);
            g.setColor(1f, 1f, 1f, 1f);
            g.fill(x, y, x + 3, y + H, a | p.accent);

            int textX = x + 7;
            if (!p.icon.isEmpty()) {
                g.renderItem(p.icon, x + 6, y + 3);
                textX = x + 26;
            }
            if (t > 0.3f) {
                g.drawString(font, p.title, textX, y + 3, a | 0x303030, false);
                if (p.subtitle != null) {
                    String sub = font.plainSubstrByWidth(p.subtitle.getString(), W - (textX - x) - 4);
                    g.drawString(font, sub, textX, y + 12, a | 0x606060, false);
                }
            }
            shown++;
        }
    }
}
