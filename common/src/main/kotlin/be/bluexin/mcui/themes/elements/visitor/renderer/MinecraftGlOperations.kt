package be.bluexin.mcui.themes.elements.visitor.renderer

import be.bluexin.mcui.GLCore
import be.bluexin.mcui.themes.elements.visitor.GLOperations
import be.bluexin.mcui.themes.miniscript.api.MiniscriptItemStack
import be.bluexin.mcui.themes.miniscript.api.MiniscriptItemStackImpl
import be.bluexin.mcui.util.Client
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.resources.ResourceLocation

internal class MinecraftGlOperations(
    private val poseStack: PoseStack,
) : GLOperations {
    override fun configureBlend(enabled: Boolean) {
        GLCore.glBlend(enabled)
    }

    override fun setColor(red: Float, green: Float, blue: Float, alpha: Float) {
        GLCore.color(red, green, blue, alpha)
    }

    override fun setColor(rgba: Int) {
        GLCore.color(rgba)
    }

    override fun getShaderColor(): FloatArray {
        return GLCore.getShaderColor()
    }

    override fun bindTexture(texture: () -> ResourceLocation) {
        GLCore.glBindTexture(texture())
    }

    override fun drawString(string: String, x: Float, y: Float, rgba: Int, shadow: Boolean, centered: Boolean) {
        // Desenhar texto troca a textura ativa pela da fonte: devolve a do tema depois, senão os
        // retângulos seguintes (ex.: barras da lista de mobs a partir do 2º) saem com a imagem da fonte.
        val texture = com.mojang.blaze3d.systems.RenderSystem.getShaderTexture(0)
        GLCore.glString(string, x.toInt(), y.toInt(), rgba, shadow, centered, poseStack)
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, texture)
    }

    override fun drawRectangle(
        x: Double,
        y: Double,
        z: Double,
        width: Double,
        height: Double,
        sourceX: Double,
        sourceY: Double,
        sourceWidth: Double,
        sourceHeight: Double,
        textureWidth: Int,
        textureHeight: Int
    ) {
        GLCore.glTexturedRectV2(
            x,
            y,
            z,
            width,
            height,
            sourceX,
            sourceY,
            sourceWidth,
            sourceHeight,
            textureWidth,
            textureHeight,
            poseStack
        )
    }

    override fun renderItemStack(
        x: Int,
        y: Int,
        partialTicks: Float,
        stack: MiniscriptItemStack
    ) {
        val mcStack = (stack as MiniscriptItemStackImpl).itemStack
        val f = mcStack.popTime - partialTicks

        if (f > 0.0f) {
            poseStack.pushPose()
            val f1 = 1.0f + f / 5.0f
            poseStack.translate((x + 8).toFloat(), (y + 12).toFloat(), 0.0f)
            poseStack.scale(1.0f / f1, (f1 + 1.0f) / 2.0f, 1.0f)
            poseStack.translate((-(x + 8)).toFloat(), (-(y + 12)).toFloat(), 0.0f)
        }

        setColor(0xFFFFFFFF.toInt())
        GLCore.withGraphics(poseStack) { it.renderItem(mcStack, x, y) }

        if (f > 0.0f) poseStack.popPose()

        GLCore.withGraphics(poseStack) { it.renderItemDecorations(Client.mc.font, mcStack, x, y) }
    }
}
