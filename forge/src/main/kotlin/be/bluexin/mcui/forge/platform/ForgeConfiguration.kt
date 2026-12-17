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
        if (constructing && active != null && active.modId == container?.modId) {
            // Mod construction : the normal Forge path.
            KotlinModLoadingContext.get().getKEventBus().addListener<ModConfigEvent.Loading> {
                if (it.config.fileName == fileName) modConfig = it.config
            }
            ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, spec, fileName)
        } else {
            // Theme settings are registered later, on resource reload : load the file ourselves.
            // O Forge só aceita um ModConfig por arquivo ("Config conflict detected!"), então a cada recarga
            // o mesmo objeto é reaproveitado, só trocando a spec e os dados (o mixin do mcui não está ativo).
            val config = themeConfigs.getOrPut(fileName) { ModConfig(ModConfig.Type.CLIENT, spec, container!!, fileName) }
            setField(config, "spec", spec)
            val data = config.handler.reader(basePath).apply(config) as CommentedFileConfig
            spec.acceptConfig(data)
            setField(config, "configData", data)
            modConfig = config
        }
    }

    override val basePath: Path
        get() = FMLPaths.CONFIGDIR.get()

    companion object {
        /** Captured while the mod is constructed, for configs registered afterwards. */
        @JvmStatic
        var container: ModContainer? = null

        /**
         * Só durante a construção do mod. O "activeContainer" do Forge fica preso no mcui depois disso,
         * e configs de tema registradas numa recarga iam pelo caminho de construção e nunca ganhavam arquivo.
         */
        @JvmStatic
        var constructing = false

        private val themeConfigs = mutableMapOf<String, ModConfig>()

        private fun setField(config: ModConfig, name: String, value: Any?) {
            ModConfig::class.java.getDeclaredField(name).apply { isAccessible = true }.set(config, value)
        }
    }
}
