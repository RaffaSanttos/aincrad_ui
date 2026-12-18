package be.bluexin.mcui.themes.miniscript

import java.util.function.Supplier

/**
 * Colônia (MineColonies) e aldeia/família/casamento (MCA) para a aba Social do menu SAO,
 * preenchidos pelas pontes do módulo forge. Sem os mods, as listas ficam vazias e as entradas somem.
 */
object SocialSource {
    /** Uma linha do menu: texto, descrição (tooltip) e o que faz ao clicar (null = só informação). */
    class Row @JvmOverloads constructor(
        @JvmField val label: String,
        @JvmField val description: List<String> = emptyList(),
        @JvmField val action: Runnable? = null,
    )

    /** MineColonies: linhas da colônia (null = mod ausente: a entrada nem aparece). */
    @JvmField
    var colony: Supplier<List<Row>>? = null

    /** MCA: aldeia, família e casamento (null = mod ausente). */
    @JvmField
    var family: Supplier<List<Row>>? = null

    fun rows(source: Supplier<List<Row>>?): List<Row> = runCatching { source?.get() }.getOrNull().orEmpty()
}
