package be.bluexin.mcui.forge.platform

import be.bluexin.mcui.config.ConfigSpecBasedConfig
import com.electronwill.nightconfig.core.file.CommentedFileConfig
import net.minecraft.resources.ResourceLocation
import net.minecraftforge.fml.ModContainer
import net.minecraftforge.fml.ModLoadingContext
import net.minecraftforge.fml.config.ModConfig
import net.minecraftforge.fml.event.config.ModConfigEvent
import net.minecraftforge.fml.loading.FMLPaths
import thedarkcolour.kotlinforforge.KotlinModLoadingContext
import java.nio.file.Path

class ForgeConfiguration(
    namespace: ResourceLocation
) : ConfigSpecBasedConfig(namespace) {

    override fun doRegister() {
        val fileName = fileName
        val active = ModLoadingContext.get().activeContainer
        if (active != null && active.modId == container?.modId) {
            // Mod construction : the normal Forge path.
            KotlinModLoadingContext.get().getKEventBus().addListener<ModConfigEvent.Loading> {
                if (it.config.fileName == fileName) modConfig = it.config
            }
            ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, spec, fileName)
        } else {
            // Theme settings are registered later, on resource reload : load the file ourselves.
            val config = ModConfig(ModConfig.Type.CLIENT, spec, container!!, fileName)
            val data = config.handler.reader(basePath).apply(config) as CommentedFileConfig
            spec.acceptConfig(data)
            modConfig = config
        }
    }

    override val basePath: Path
        get() = FMLPaths.CONFIGDIR.get()

    companion object {
        /** Captured while the mod is constructed, for configs registered afterwards. */
        @JvmStatic
        var container: ModContainer? = null
    }
}
