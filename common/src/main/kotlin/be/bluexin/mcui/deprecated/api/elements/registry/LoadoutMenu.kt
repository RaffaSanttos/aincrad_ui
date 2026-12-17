package be.bluexin.mcui.deprecated.api.elements.registry

import be.bluexin.mcui.deprecated.api.elements.CategoryButton
import be.bluexin.mcui.deprecated.api.elements.IconLabelElement
import be.bluexin.mcui.themes.miniscript.LoadoutSource
import be.bluexin.mcui.util.IconCore

/**
 * Aba "Equipadas" do Perfil: Esquiva, Bloqueio, Mobilidade, Identidade e as 3 Passivas do Epic Fight.
 * Clicar num espaço abre todas as habilidades aprendidas daquele tipo; clicar numa equipa.
 * A lista é refeita a cada abertura, e depois de cada troca.
 */
fun CategoryButton.loadoutMenu() {
    if (!LoadoutSource.available) return
    +object : CategoryButton(IconLabelElement(IconCore.SKILLS, "Equipadas", description = mutableListOf("Habilidades do Epic Fight em uso")), this, null) {
        init {
            // Market com a tela própria: clicar em "Equipadas" abre a tela no estilo SAO.
            onClick { _, _ ->
                if (!LoadoutSource.open()) {
                    if (!selected) open() else close()
                }
                true
            }
        }

        override fun show() {
            super.show()
            elements.clear()
            val slots = LoadoutSource.slots()
            if (slots.isEmpty()) {
                +IconLabelElement(IconCore.NONE, "Nenhum espaço disponível").apply { disabled = true }
            } else slots.forEach { +SlotButton(it, this) }
            if (!selected) elementsSequence.forEach { it.hide() }
        }

        override fun hide() {
            super.hide()
            elements.clear()
        }
    }
}

private fun rowLabel(slot: LoadoutSource.Slot, skillName: String = slot.skillName) =
    "${slot.label}: ${skillName.ifEmpty { "—" }}"

/** Um espaço (ex.: "Esquiva: Passo"). Os filhos são as habilidades aprendidas que cabem nele. */
private class SlotButton(private var slot: LoadoutSource.Slot, parent: CategoryButton) :
    CategoryButton(
        IconLabelElement(IconCore.SKILLS, rowLabel(slot), description = LoadoutSource.wrap(slot.description)),
        parent, null
    ) {

    override fun show() {
        super.show()
        rebuild()
    }

    private fun rebuild(justEquipped: String? = null) {
        elements.clear()
        val options = LoadoutSource.options(slot.id)
        val current = justEquipped ?: slot.skillId
        val cooldown = LoadoutSource.cooldown(slot.id)
        if (cooldown > 0) +IconLabelElement(IconCore.NONE, "Troca em ${cooldown}s").apply { disabled = true }
        if (options.isEmpty()) {
            +IconLabelElement(IconCore.NONE, "Nenhuma aprendida", description = mutableListOf("Libere nas árvores de Habilidades")).apply { disabled = true }
        }
        options.forEach { opt ->
            val equipped = opt.id == current
            val label = when {
                equipped -> "✔ ${opt.name}"
                opt.elsewhere -> "${opt.name} (em uso)"
                else -> opt.name
            }
            +IconLabelElement(if (equipped) IconCore.CONFIRM else IconCore.SKILLS, label, description = LoadoutSource.wrap(opt.description)).apply {
                onClick { _, _ ->
                    if (!equipped) {
                        LoadoutSource.equip(slot.id, opt.id)
                        changed(opt.id, opt.name, opt.description)
                    }
                    true
                }
            }
        }
        if (current.isNotEmpty()) {
            +IconLabelElement(IconCore.CANCEL, "Remover").apply {
                onClick { _, _ ->
                    LoadoutSource.clear(slot.id)
                    changed("", "", "")
                    true
                }
            }
        }
        if (selected) elementsSequence.forEach { it.show() } else elementsSequence.forEach { it.hide() }
    }

    /** Atualiza na hora (o servidor confirma logo depois; se recusar, a próxima abertura mostra o real). */
    private fun changed(id: String, name: String, description: String) {
        slot = slot.copy(skillId = id, skillName = name, description = description)
        (delegate as? IconLabelElement)?.label = rowLabel(slot)
        delegate.description.clear()
        delegate.description.addAll(LoadoutSource.wrap(description))
        rebuild(id)
    }
}
