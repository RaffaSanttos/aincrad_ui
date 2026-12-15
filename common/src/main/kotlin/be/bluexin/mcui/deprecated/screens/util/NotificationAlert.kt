package be.bluexin.mcui.deprecated.screens.util

import be.bluexin.mcui.deprecated.api.screens.IIcon
import be.bluexin.mcui.util.Client
import be.bluexin.mcui.util.IconCore
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.toasts.Toast
import net.minecraft.client.gui.components.toasts.ToastComponent

class NotificationAlert(val icon: IIcon, val title: String, val subtitle: String) : Toast {

    private var firstDrawTime: Long = 0
    private var newDisplay = true

    override fun render(guiGraphics: GuiGraphics, toastGui: ToastComponent, delta: Long): Toast.Visibility {
        if (newDisplay) {
            firstDrawTime = delta
            newDisplay = false
//            SoundCore.MESSAGE.play()
        }

//        GlStateManager.color(1.0f, 1.0f, 1.0f)
        guiGraphics.blit(Toast.TEXTURE, 0, 0, 0, 96, 160, 32)
        icon.glDraw(6, 8, guiGraphics.pose())

        if (subtitle.isEmpty()) {
            guiGraphics.drawString(toastGui.minecraft.font, title, 25, 12, -11534256, false)
        } else {
            guiGraphics.drawString(toastGui.minecraft.font, title, 25, 7, -11534256, false)
            guiGraphics.drawString(toastGui.minecraft.font, subtitle, 25, 18, -16777216, false)
        }
        return if (delta - firstDrawTime < 5000L) Toast.Visibility.SHOW else Toast.Visibility.HIDE
    }

    companion object {
        fun new(icon: IconCore, title: String, subtitle: String) {
            Client.mc.toasts.addToast(NotificationAlert(icon, title, subtitle))
        }
    }
}
