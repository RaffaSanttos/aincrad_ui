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

package be.bluexin.mcui.util

import be.bluexin.mcui.deprecated.api.screens.IIcon
import be.bluexin.mcui.GLCore
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.resources.ResourceLocation
import java.util.*

enum class IconCore : IIcon {

    NONE {
        override fun glDraw(
            x: Int,
            y: Int,
            z: Float,
            poseStack: PoseStack
        ) = Unit
        override fun glDrawUnsafe(x: Int, y: Int, poseStack: PoseStack) = Unit
        override fun getRL(): ResourceLocation? = null
    },
    OPTION,
    HELP,
    LOGOUT,
    CANCEL,
    CONFIRM,
    SETTINGS,
    NAVIGATION,
    MESSAGE,
    SOCIAL,
    PROFILE,
    EQUIPMENT,
    ITEMS,
    SKILLS,
    GUILD,
    PARTY,
    FRIEND,
    CREATE,
    INVITE,
    QUEST,
    FIELD_MAP,
    DUNGEON_MAP,
    ARMOR,
    ACCESSORY,
    MESSAGE_RECEIVED,
    CRAFTING,
    SPRINTING,
    SNEAKING;

    override fun glDraw(x: Int, y: Int, z: Float, poseStack: PoseStack) {
        GLCore.glBlend(true)
        GLCore.glBindTexture(rl)
        glDrawUnsafe(x, y, poseStack)
        GLCore.glBlend(false)
    }

    override fun glDrawUnsafe(x: Int, y: Int, poseStack: PoseStack) {
        GLCore.glTexturedRectV2(
            x.toDouble(), y.toDouble(), width = 16.0, height = 16.0,
            srcX = 0.0, srcY = 0.0, srcWidth = 256.0, srcHeight = 256.0, poseStack = poseStack
        )
    }

    override fun getRL(): ResourceLocation? {
        return rl
    }

    val rl: ResourceLocation by lazy { ResourceLocation("saoui", "textures/sao/" + path) }

    val path = "menu/icons/${name.lowercase(Locale.ROOT).replace("_", "")}.png"
}
