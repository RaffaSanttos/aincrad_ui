/*
 * Copyright (C) 2016-2024 Arnaud 'Bluexin' Solé
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package be.bluexin.mcui.deprecated.screens.menus

import be.bluexin.mcui.deprecated.api.elements.CategoryButton
import be.bluexin.mcui.deprecated.api.elements.IconElement
import be.bluexin.mcui.deprecated.api.elements.NeoElement
import be.bluexin.mcui.deprecated.api.elements.registry.ElementRegistry
import be.bluexin.mcui.deprecated.api.screens.IIcon
import be.bluexin.mcui.deprecated.screens.CoreGUI
import be.bluexin.mcui.util.Client
import be.bluexin.mcui.util.math.Vec2d
import be.bluexin.mcui.util.math.vec

/**
 * Part of saoui by Bluexin, released under GNU GPLv3.
 *
 * @author Bluexin
 */
class IngameMenu(
    elements: MutableList<NeoElement> = mutableListOf(),
    /** Opened with the inventory key : start on Profile > Items, and close with the same key. */
    private val inventoryMode: Boolean = false,
) : CoreGUI<Unit>(Vec2d.ZERO, elements = elements) {

    private var ticksOpen = 0

    override fun tick() {
        super.tick()
        if (!inventoryMode) return
        when (++ticksOpen) {
            1 -> (elements.firstOrNull() as? CategoryButton)?.open()
            8 -> (elements.firstOrNull() as? CategoryButton)?.elements
                ?.filterIsInstance<CategoryButton>()
                ?.firstOrNull { (it.delegate as? be.bluexin.mcui.deprecated.api.elements.IconLabelElement)?.label?.contains("Item", ignoreCase = true) == true }
                ?.open()
        }
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        if (inventoryMode && ticksOpen > 2 && Client.mc.options.keyInventory.matches(keyCode, scanCode)) {
            onClose()
            Client.mc.setScreen(null)
            return true
        }
        return super.keyPressed(keyCode, scanCode, modifiers)
    }

    /** Painel Perfil mostrado direto na pausa, enquanto nenhuma categoria estiver aberta. */
    private var panelFade = 0f
    private var statusFade = 0f

    override fun render(poseStack: com.mojang.blaze3d.vertex.PoseStack, mouseX: Int, mouseY: Int, partialTicks: Float) {
        super.render(poseStack, mouseX, mouseY, partialTicks)
        val player = Client.mc.player ?: return
        val anyOpen = elements.any { (it as? CategoryButton)?.selected == true }
        val profileCat = elements.firstOrNull() as? CategoryButton
        // Some quando uma sub-aba do Perfil (ex.: Crafting) abre: o menu desliza para a esquerda e ocuparia o lugar.
        val profileOpen = profileCat?.selected == true &&
            profileCat.elements.none { (it as? CategoryButton)?.selected == true }
        statusFade += ((if (profileOpen && subGui == null) 1f else 0f) - statusFade) * (Client.mc.deltaFrameTime * 0.35f).coerceIn(0f, 1f)
        if (statusFade > 0.05f) be.bluexin.mcui.themes.miniscript.StatusPanelSource.renderer?.let { r ->
            poseStack.pushPose()
            poseStack.translate(0f, 0f, 50f)
            be.bluexin.mcui.GLCore.withGraphics(poseStack) { g ->
                r.render(g, (pos.x + 118).toInt(), height, statusFade, mouseX, mouseY)
            }
            poseStack.popPose()
        }
        val target = if (inventoryMode || anyOpen || subGui != null) 0f else 1f
        panelFade += (target - panelFade) * (Client.mc.deltaFrameTime * 0.35f).coerceIn(0f, 1f)
        if (panelFade < 0.05f) return
        val w = 110
        val h = 190
        val x = (pos.x - w - 19).toInt()
        val y = (height - h) / 2
        poseStack.pushPose()
        poseStack.translate(0f, 0f, 50f)
        be.bluexin.mcui.GLCore.withGraphics(poseStack) { g ->
            be.bluexin.mcui.deprecated.api.elements.ProfileElement.drawPanel(
                g, player, x, y, w, h, panelFade, mouseX.toFloat(), mouseY.toFloat()
            )
        }
        poseStack.popPose()
    }

    var loggingOut = false

    override var result: Unit
        get() = Unit
        set(_) {}

    override fun init() {
        elements.clear()
        val defaultList = getDefaultElements()
        // TODO : now we hooked up ElementRegistry this event is being sent more than before !
//        val event = MenuBuildingEvent(defaultList)
//        MinecraftForge.EVENT_BUS.post(event)
        /*event.elements.forEach {
            it.parent = this
            it.show()
            +basicAnimation(it, "pos") {
                duration = 20f
                from = Vec2d.ZERO
                easing = Easing.easeInOutQuint
            }
        }
        elements.addAll(event.elements)*/

        defaultList.forEach {
            it.parent = this
            it.show()
        }
        elements.addAll(defaultList)

        pos = vec(width / 2.0 - 10, (height - elements.size * 20) / 2.0)
        destination = pos
//        SoundCore.ORB_DROPDOWN.play()

        if (!hasChecked) {
            /*if (!SAOCore.isSAOMCLibServerSide) {
                openGui(
                    PopupNotice(
                        format("notificationSAOMCLibTitle"),
                        listOf(format("notificationSAOMCLibDesc"), format("notificationSAOMCLibDesc2")),
                        ""
                    )
                )
            }*/
            hasChecked = true
        }
    }

    /*override fun updateScreen() {
        if (loggingOut) {
            UIUtil.closeGame()
        } else {
            CraftingUtil.updateItemHelper()
            super.updateScreen()
        }
    }*/

    fun getDefaultElements(): List<NeoElement> {
        return ElementRegistry.registeredElements[ElementRegistry.Type.INGAMEMENU]
            ?: ElementRegistry.getDefaultElements()
    }

    override fun isPauseScreen(): Boolean {
        return loggingOut || super.isPauseScreen()
    }

    companion object {
        val mc = Client.mc
        var hasChecked: Boolean = false
        fun tlCategory(
            icon: IIcon,
            index: Int,
            description: MutableList<String> = mutableListOf(),
            body: (CategoryButton.() -> Unit)? = null
        ): CategoryButton {
            return CategoryButton(IconElement(icon, vec(0, 25 * index), description = description), null, body)
        }
    }
}
