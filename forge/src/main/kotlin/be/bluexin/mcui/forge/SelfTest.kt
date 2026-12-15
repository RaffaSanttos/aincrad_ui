package be.bluexin.mcui.forge

import be.bluexin.mcui.Constants
import be.bluexin.mcui.deprecated.screens.menus.IngameMenu
import be.bluexin.mcui.util.Client
import net.minecraft.client.Screenshot
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.world.Difficulty
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.GameType
import net.minecraft.world.level.LevelSettings
import net.minecraft.world.level.WorldDataConfiguration
import net.minecraft.world.level.levelgen.WorldOptions
import net.minecraft.world.level.levelgen.presets.WorldPresets
import net.minecraftforge.event.TickEvent
import net.minecraftforge.eventbus.api.SubscribeEvent

/**
 * Dev-only check, enabled with -Daincradui.selftest=true (gradle runClient -Pselftest) :
 * creates a world, screenshots the HUD and the SAO menu into screenshots/, then quits.
 */
object SelfTest {
    val enabled = System.getProperty("aincradui.selftest") == "true"
    private var started = false
    private var ticks = 0
    private val STAY = System.getProperty("aincradui.selftest.stay") == "true"

    @SubscribeEvent
    fun onTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.END) return
        val mc = Client.mc
        if (!started) {
            if (mc.screen !is TitleScreen && mc.screen !is net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) return
            started = true
            val settings = LevelSettings(
                "selftest", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, GameRules(), WorldDataConfiguration.DEFAULT
            )
            mc.createWorldOpenFlows().createFreshLevel(
                "selftest", settings, WorldOptions(1L, false, false), WorldPresets::createNormalWorldDimensions
            )
            return
        }
        if (mc.player == null || STAY) return
        ticks++
        when (ticks) {
            150 -> mc.singleplayerServer?.playerList?.getPlayer(mc.player!!.uuid)?.inventory
                ?.add(net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_LOG, 4))
            200 -> shot("selftest_hud.png")
            210 -> mc.pauseGame(false)
            260 -> {
                Constants.LOG.info("SELFTEST screen after Esc: ${mc.screen?.javaClass?.name}")
                shot("selftest_menu.png")
            }
            270 -> (mc.screen as? IngameMenu)?.let { menu ->
                // Opens the first category, like a click on its icon.
                menu.mouseClicked(menu.pos.x + 9, menu.pos.y + 9, 0)
            }
            320 -> shot("selftest_menu_open.png")
            330 -> craftingCat()?.open()
            370 -> {
                Constants.LOG.info("SELFTEST crafting: " + craftingCat()?.elements?.joinToString { (it as? be.bluexin.mcui.deprecated.api.elements.IconLabelElement)?.label.toString() })
                shot("selftest_crafting.png")
                (craftingCat()?.elements?.firstOrNull() as? be.bluexin.mcui.deprecated.api.elements.IconElement)
                    ?.onClickBody?.invoke(be.bluexin.mcui.util.math.Vec2d.ZERO, be.bluexin.mcui.deprecated.screens.MouseButton.LEFT)
            }
            410 -> {
                val inv = mc.singleplayerServer?.playerList?.getPlayer(mc.player!!.uuid)?.inventory
                Constants.LOG.info("SELFTEST after craft: logs=" + inv?.countItem(net.minecraft.world.item.Items.OAK_LOG) +
                    " planks=" + inv?.countItem(net.minecraft.world.item.Items.OAK_PLANKS))
            }
            415 -> craftingCat()?.close()
            420 -> (mc.screen as? IngameMenu)?.let { menu ->
                val settings = menu.elements.lastOrNull() as? be.bluexin.mcui.deprecated.api.elements.CategoryButton
                settings?.open()
                val logout = settings?.elements?.lastOrNull() as? be.bluexin.mcui.deprecated.api.elements.CategoryButton
                logout?.delegate?.onClickBody?.invoke(be.bluexin.mcui.util.math.Vec2d.ZERO, be.bluexin.mcui.deprecated.screens.MouseButton.LEFT)
            }
            435 -> {
                Constants.LOG.info("SELFTEST logout popup: " + mc.screen?.javaClass?.simpleName + " level=" + (mc.level != null))
                shot("selftest_logout.png")
            }
            440 -> (mc.screen as? be.bluexin.mcui.forge.aincrad.SaoPopup)?.onClose()
            450 -> ((mc.screen as? IngameMenu)?.elements?.lastOrNull() as? be.bluexin.mcui.deprecated.api.elements.CategoryButton)?.open()
            465 -> (mc.screen as? IngameMenu)?.let { menu ->
                val settings = menu.elements.lastOrNull() as? be.bluexin.mcui.deprecated.api.elements.CategoryButton
                (settings?.elements?.firstOrNull() as? be.bluexin.mcui.deprecated.api.elements.CategoryButton)?.open()
            }
            480 -> shot("selftest_options.png")
            485 -> (mc.screen as? IngameMenu)?.let { it.mouseScrolled(10.0, 10.0, -1.0); it.mouseScrolled(10.0, 10.0, -1.0) }
            500 -> shot("selftest_options_scrolled.png")
            520 -> {
                Constants.LOG.info("SELFTEST done")
                mc.stop()
            }
        }
    }

    private fun shot(name: String) {
        val mc = Client.mc
        Screenshot.grab(mc.gameDirectory, name, mc.mainRenderTarget) { Constants.LOG.info("SELFTEST ${it.string}") }
    }

    private fun craftingCat(): be.bluexin.mcui.deprecated.api.elements.CategoryButton? =
        ((Client.mc.screen as? IngameMenu)?.elements?.firstOrNull() as? be.bluexin.mcui.deprecated.api.elements.CategoryButton)
            ?.elements?.filterIsInstance<be.bluexin.mcui.deprecated.api.elements.CategoryButton>()
            ?.firstOrNull { it.delegate is be.bluexin.mcui.deprecated.api.elements.CraftingElement }
}
