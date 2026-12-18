package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Partes trazidas do Aincrad UI (versão Java) para o MCUI: avisos, sons e a ponte com o Aincrad Market.
 * Só no cliente; chamado pelo MCUIForgeCore.
 */
public final class AincradClient {
    private AincradClient() {}

    public static void init(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.register(SaoNotifications.class);
        MinecraftForge.EVENT_BUS.register(DeathShatter.class);
        MinecraftForge.EVENT_BUS.register(MobBarRenderer.class);
        MinecraftForge.EVENT_BUS.register(SaoScreenSkin.class);
        MinecraftForge.EVENT_BUS.addListener(AincradClient::onScreenOpening);
        modBus.addListener(AincradClient::overlays);
        // Saldo de Col na caixa ao lado do LV (fragmento health_box do tema).
        be.bluexin.mcui.themes.miniscript.ColSource.provider = () -> MarketCompat.shown() ? MarketCompat.formatted() : "";
        // LV próprio do Aincrad Market (estilo SAO) no lugar do nível de XP na HUD, no perfil e nos avisos.
        if (MarketCompat.available()) {
            be.bluexin.mcui.themes.miniscript.LevelSource.provider = new be.bluexin.mcui.themes.miniscript.LevelSource.Provider() {
                @Override public boolean active() { return MarketCompat.levelActive(); }
                @Override public int level() { return MarketCompat.level(); }
                @Override public float progress() { return MarketCompat.progress(); }
            };
            if (MarketCompat.canOpenAttributes())
                be.bluexin.mcui.themes.miniscript.AttributesSource.open = MarketCompat::openAttributes;
            // Não dá para perguntar se há árvores aqui: elas só chegam do servidor ao entrar no mundo,
            // e esta parte roda ao abrir o jogo. Basta o mercado ter a tela.
            if (MarketCompat.hasSkillsScreen())
                be.bluexin.mcui.themes.miniscript.AttributesSource.openSkills = MarketCompat::openSkills;
        }
        // Estamina do Epic Fight como barra do HUD, embaixo da vida (e a barra própria dele escondida).
        if (EpicFightCompat.present()) {
            be.bluexin.mcui.themes.miniscript.StaminaSource.provider = EpicFightCompat::stamina;
            MinecraftForge.EVENT_BUS.register(EpicFightCompat.class);
        }
        // Mana do Epic Arcana como barra do HUD (a barra própria dele escondida) e o Grimório no menu SAO.
        // Colônia (MineColonies) e aldeia, família e casamento (MCA) na aba Social do menu SAO.
        if (ColonyCompat.present()) be.bluexin.mcui.themes.miniscript.SocialSource.colony = ColonyCompat::rows;
        if (McaCompat.present()) be.bluexin.mcui.themes.miniscript.SocialSource.family = McaCompat::rows;
        if (ArcanaCompat.present()) {
            be.bluexin.mcui.themes.miniscript.MagicSource.mana = ArcanaCompat::mana;
            be.bluexin.mcui.themes.miniscript.MagicSource.menus = ArcanaCompat::menus;
            MinecraftForge.EVENT_BUS.register(ArcanaCompat.class);
        }
        // Efeitos e durabilidade ao lado do Perfil no ESC.
        be.bluexin.mcui.themes.miniscript.StatusPanelSource.renderer = (g, x, screenH, alpha, mx, my) -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null) return;
            int maxH = screenH - 8;
            int h = Math.min(maxH, SaoEquipment.statusHeight(mc.player));
            int y = net.minecraft.util.Mth.clamp(screenH / 2 - h / 2, 4, Math.max(4, screenH - h - 4));
            SaoEquipment.renderStatusPanel(g, mc.font, mc.player, x, y, 150, maxH, alpha, mx, my);
        };
        // Confirmações do menu (ex.: sair do mundo) com o popup SAO.
        be.bluexin.mcui.themes.miniscript.ConfirmSource.provider = (title, text, label, onConfirm) ->
                new SaoPopup(net.minecraft.client.Minecraft.getInstance().screen, title, net.minecraft.world.item.ItemStack.EMPTY,
                        java.util.List.of(net.minecraft.network.chat.Component.literal(text)))
                        .option(label, "logout", onConfirm)
                        .option("Cancelar", "cancel", null)
                        .open();
        // Guerreiros do Epic Vanguard no modo Seguir entram na equipe do tema.
        be.bluexin.mcui.themes.miniscript.PartySource.provider = () -> {
            if (!OptionCore.VANGUARD_PARTY.isEnabled() || !VanguardCompat.present()) return java.util.List.of();
            java.util.List<be.bluexin.mcui.themes.miniscript.PartyMember> list = new java.util.ArrayList<>();
            for (VanguardCompat.Member m : VanguardCompat.followers())
                list.add(new be.bluexin.mcui.themes.miniscript.PartyMember(m.entity(), m.name(), m.level()));
            return list;
        };
    }

    /** Troca a tela de morte pela do SAO (opção "Default Death" desligada; hardcore fica com a do Minecraft). */
    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof DeathScreen death && !OptionCore.DEFAULT_DEATH_SCREEN.isEnabled()) {
            Minecraft mc = Minecraft.getInstance();
            boolean hardcore = mc.level != null && mc.level.getLevelData().isHardcore();
            if (!hardcore) event.setNewScreen(new SaoDeathScreen(causeOf(death)));
        } else if (event.getNewScreen() instanceof TitleScreen && OptionCore.SAO_TITLE_SCREEN.isEnabled()
                && !SaoTitleScreen.showVanilla) {
            event.setNewScreen(new SaoTitleScreen());
        } else if (event.getNewScreen() != null && event.getNewScreen().getClass() == InventoryScreen.class) {
            // Só a classe exata: o inventário do criativo e telas de outros mods ficam como estão.
            Minecraft mc = Minecraft.getInstance();
            if (SaoInventoryScreen.vanillaOnce) SaoInventoryScreen.vanillaOnce = false;
            else if (!OptionCore.DEFAULT_INVENTORY.isEnabled() && mc.player != null && !mc.player.isCreative())
                event.setNewScreen(new SaoInventoryScreen(null, SaoInventoryScreen.Filter.ALL));
        }
    }

    /**
     * A mensagem de morte fica num campo privado da DeathScreen. Procura pelo tipo
     * (o primeiro Component final), para funcionar no jar ofuscado sem depender do nome.
     */
    private static Component causeOf(DeathScreen screen) {
        for (Field f : DeathScreen.class.getDeclaredFields()) {
            if (f.getType() == Component.class && Modifier.isFinal(f.getModifiers()) && !Modifier.isStatic(f.getModifiers())) {
                try {
                    f.setAccessible(true);
                    return (Component) f.get(screen);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.CHAT_PANEL.id(), "aincrad_notifications", SaoNotifications::render);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "aincrad_equipment", SaoEquipment::renderHud);
    }
}
