package be.bluexin.mcui.forge

import be.bluexin.mcui.Constants
import be.bluexin.mcui.deprecated.screens.menus.IngameMenu
import be.bluexin.mcui.themes.elements.visitor.renderer.ModernElementRenderer
import be.bluexin.mcui.themes.meta.ThemeDefinition
import be.bluexin.mcui.themes.meta.ThemeManager
import be.bluexin.mcui.themes.miniscript.HudDrawContext
import be.bluexin.mcui.themes.miniscript.PartialTicksTracker
import be.bluexin.mcui.themes.miniscript.PoseStackTracker
import be.bluexin.mcui.util.Client
import com.mojang.blaze3d.platform.InputConstants
import be.bluexin.mcui.config.OptionCore
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.minecraft.util.profiling.ProfilerFiller
import net.minecraftforge.api.distmarker.Dist
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent
import net.minecraftforge.client.event.RenderGuiEvent
import net.minecraftforge.client.event.RenderGuiOverlayEvent
import net.minecraftforge.client.event.ScreenEvent
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Loads the themes on every resource reload. */

object MCUIForgeReload : KoinComponent {
    private val themeManager by inject<ThemeManager>()

    @SubscribeEvent
    fun onRegisterReloadListeners(event: RegisterClientReloadListenersEvent) {
        // Themes register settings and textures, which isn't thread-safe : do everything on the main thread.
        event.registerReloadListener(ResourceManagerReloadListener { resourceManager ->
            themeManager.applyData(themeManager.loadData(resourceManager), resourceManager)
        })
    }
}

/** Draws the theme HUD and swaps the pause screen for the SAO menu. */

object MCUIForgeClient : KoinComponent {
    private val themeManager by inject<ThemeManager>()
    private val context by inject<HudDrawContext>()
    private val partialTicksTracker by inject<PartialTicksTracker>()
    private val poseStackTracker by inject<PoseStackTracker>()
    private val renderer by inject<ModernElementRenderer>()

    private var hudFailed = false

    /**
     * Partes do HUD do Minecraft que o HUD do tema substitui, cada uma ligada à sua opção em
     * Debug > Render System (ligada = o HUD SAO assume aquela parte). A mira e a vida da montaria
     * ficam com o Minecraft: o tema não tem uma versão delas que sirva.
     */
    private val replacedOverlays by lazy {
        mapOf(
            VanillaGuiOverlay.HOTBAR.id() to OptionCore.RENDER_HOTBAR,
            VanillaGuiOverlay.PLAYER_HEALTH.id() to OptionCore.RENDER_HEALTH,
            VanillaGuiOverlay.FOOD_LEVEL.id() to OptionCore.RENDER_FOOD,
            VanillaGuiOverlay.ARMOR_LEVEL.id() to OptionCore.RENDER_ARMOR,
            VanillaGuiOverlay.AIR_LEVEL.id() to OptionCore.RENDER_AIR,
            VanillaGuiOverlay.EXPERIENCE_BAR.id() to OptionCore.RENDER_EXPERIENCE,
            VanillaGuiOverlay.JUMP_BAR.id() to OptionCore.RENDER_JUMPBAR,
            VanillaGuiOverlay.POTION_ICONS.id() to OptionCore.RENDER_POTION_ICONS,
        )
    }

    private val hudActive get() = !hudFailed && themeManager.activeHud != null

    @SubscribeEvent
    fun onOverlay(event: RenderGuiOverlayEvent.Pre) {
        if (!hudActive || Client.mc.player?.isSpectator != false) return
        if (replacedOverlays[event.overlay.id()]?.isEnabled == true) event.isCanceled = true
    }

    @SubscribeEvent
    fun onRenderGui(event: RenderGuiEvent.Post) {
        val mc = Client.mc
        if (!hudActive || mc.options.hideGui || mc.player == null) return
        val hud = themeManager.activeHud ?: return
        val graphics = event.guiGraphics
        val poseStack = graphics.pose()
        try {
            context.setTime(event.partialTick)
            partialTicksTracker.partialTicks = event.partialTick
            poseStackTracker.poseStack = poseStack
            poseStackTracker.withStack(poseStack) { renderer.render(hud, poseStack) }
        } catch (e: Throwable) {
            hudFailed = true // gives the vanilla HUD back instead of crashing every frame
            Constants.LOG.error("Couldn't render the theme HUD", e)
        }
    }

    @SubscribeEvent
    fun onRenderTick(event: net.minecraftforge.event.TickEvent.RenderTickEvent) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.START)
            be.bluexin.mcui.deprecated.api.elements.animator.Animator.renderTick()
    }

    @SubscribeEvent
    fun onClientTick(event: net.minecraftforge.event.TickEvent.ClientTickEvent) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return
        be.bluexin.mcui.deprecated.api.elements.animator.Animator.clientTick()
        updateNearby()
    }

    /** Mobs perto do jogador para a lista do HUD (fragmento entity_health), do mais perto ao mais longe. */
    private fun updateNearby() {
        val mc = Client.mc
        val player = mc.player
        val level = mc.level
        if (player == null || level == null || !be.bluexin.mcui.config.OptionCore.ENEMY_ONSCREEN_HEALTH.isEnabled) {
            context.setNearbyEntities(emptyList())
            return
        }
        val range = 8.0
        val list = level.getEntities(player, player.boundingBox.inflate(range))
            .filterIsInstance<net.minecraft.world.entity.LivingEntity>()
            .filter {
                it !is net.minecraft.world.entity.decoration.ArmorStand && it.isAlive &&
                    !it.isInvisibleTo(player) && it.distanceToSqr(player) <= range * range
            }
            .sortedBy { it.distanceToSqr(player) }
            .take(5)
        context.setNearbyEntities(list)
    }

    @SubscribeEvent
    fun onScreenOpening(event: ScreenEvent.Opening) {
        val mc = Client.mc
        // Only from the game itself : the SAO menu's "Menu" entry still reaches the vanilla pause screen.
        if (event.newScreen !is PauseScreen || event.currentScreen != null || mc.player == null) return
        if (InputConstants.isKeyDown(mc.window.window, InputConstants.KEY_F3)) return
        event.newScreen = IngameMenu()
    }

    // Disabled: the player needs the real inventory on E. The SAO Items menu is view-only.
    @Suppress("unused")
    fun onInventoryOpening(event: ScreenEvent.Opening) {
        val mc = Client.mc
        // Survival inventory only : creative keeps its item tabs.
        if (event.newScreen !is net.minecraft.client.gui.screens.inventory.InventoryScreen || mc.player == null) return
        if (mc.player!!.isCreative || InputConstants.isKeyDown(mc.window.window, InputConstants.KEY_F3)) return
        event.newScreen = IngameMenu(inventoryMode = true)
    }

    /** Lines of the menu's Profile panel, including the market balance. */
    val stats = object : be.bluexin.mcui.deprecated.api.info.PlayerStatsProvider {
        override fun getStatsString(player: net.minecraft.world.entity.player.Player): List<String> = listOfNotNull(
            "Vida: %.0f / %.0f".format(player.health, player.maxHealth),
            "Armadura: ${player.armorValue}",
            "LV: ${be.bluexin.mcui.themes.miniscript.LevelSource.level(player)}",
            if (be.bluexin.mcui.forge.aincrad.MarketCompat.levelActive()) "XP: ${player.experienceLevel}" else null,
            colText(),
        )
    }

    fun colText(): String? =
        if (be.bluexin.mcui.forge.aincrad.MarketCompat.shown()) be.bluexin.mcui.forge.aincrad.MarketCompat.formatted() else null
}
