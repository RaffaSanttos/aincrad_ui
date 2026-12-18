package be.bluexin.mcui.deprecated.api.elements.registry

import be.bluexin.mcui.deprecated.api.elements.CategoryButton
import be.bluexin.mcui.deprecated.api.elements.IconLabelElement
import be.bluexin.mcui.deprecated.api.screens.IIcon
import be.bluexin.mcui.themes.miniscript.SocialSource
import be.bluexin.mcui.util.IconCore
import java.util.function.Supplier

/**
 * Uma entrada da aba Social montada pelas pontes (MineColonies, MCA). Some quando o mod não está instalado.
 * As linhas são refeitas a cada abertura: informações (sem clique) e ações que abrem as telas do mod.
 */
fun CategoryButton.socialSourceMenu(icon: IIcon, label: String, source: Supplier<List<SocialSource.Row>>?) {
    if (source == null) return
    +object : CategoryButton(IconLabelElement(icon, label), this, null) {
        override fun show() {
            super.show()
            elements.clear()
            val rows = SocialSource.rows(source)
            if (rows.isEmpty()) {
                +IconLabelElement(IconCore.NONE, "Nada por aqui ainda").apply { disabled = true }
            } else rows.forEach { row ->
                val action = row.action
                +IconLabelElement(
                    if (action == null) IconCore.NONE else icon,
                    row.label,
                    description = row.description.toMutableList()
                ).apply {
                    if (action == null) disabled = true
                    else onClick { _, _ ->
                        action.run()
                        true
                    }
                }
            }
            if (!selected) elementsSequence.forEach { it.hide() }
        }

        override fun hide() {
            super.hide()
            elements.clear()
        }
    }
}
