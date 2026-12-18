package be.bluexin.mcui.forge

import be.bluexin.mcui.Constants
import be.bluexin.mcui.MCUICore
import be.bluexin.mcui.commands.McuiCommand
import be.bluexin.mcui.forge.platform.ForgeConfiguration
import net.minecraftforge.fml.ModLoadingContext
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.event.RegisterCommandsEvent
import net.minecraftforge.fml.common.Mod
import net.minecraftforge.fml.loading.FMLEnvironment
import net.minecraftforge.api.distmarker.Dist
import thedarkcolour.kotlinforforge.KotlinModLoadingContext

@Mod(Constants.MOD_ID)
object MCUIForgeCore {
    init {
        ForgeConfiguration.container = ModLoadingContext.get().activeContainer
        ForgeConfiguration.constructing = true
        gnu.jel.ImageLoader.parentLoader = MCUIForgeCore::class.java.classLoader
        MCUICore.init()

        MinecraftForge.EVENT_BUS.addListener(MCUIForgeCore::registerCommands)
        if (FMLEnvironment.dist == Dist.CLIENT) {
            KotlinModLoadingContext.get().getKEventBus().addListener(MCUIForgeReload::onRegisterReloadListeners)
            MinecraftForge.EVENT_BUS.register(MCUIForgeClient)
            be.bluexin.mcui.forge.aincrad.AincradClient.init(KotlinModLoadingContext.get().getKEventBus())
            if (SelfTest.enabled) MinecraftForge.EVENT_BUS.register(SelfTest)
            if (SocialShot.enabled) MinecraftForge.EVENT_BUS.register(SocialShot)
            be.bluexin.mcui.util.PlayerStats.init(MCUIForgeClient.stats)
        }
        ForgeConfiguration.constructing = false
    }

    private fun registerCommands(event: RegisterCommandsEvent) {
        McuiCommand.setup(event.dispatcher)
    }
}