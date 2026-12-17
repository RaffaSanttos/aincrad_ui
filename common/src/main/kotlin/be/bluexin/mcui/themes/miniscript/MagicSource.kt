package be.bluexin.mcui.themes.miniscript

import java.util.function.Supplier
import kotlin.math.exp

/**
 * Magia do Epic Arcana (mod "grimal"), preenchida pela ponte no módulo forge:
 * a mana para a barra do HUD e as telas de magia para o menu SAO. Sem o mod, fica tudo vazio.
 */
object MagicSource {
    /** {atual, máxima}, ou null quando não há mana (mod ausente). */
    @JvmField
    var mana: Supplier<FloatArray?> = Supplier { null }

    /** Telas de magia para o menu SAO, na ordem: nome mostrado e o que abre. A primeira é a principal. */
    @JvmField
    var menus: Supplier<List<Pair<String, Runnable>>> = Supplier { emptyList() }

    private var shown = -1f
    private var last = 0L

    private fun read(): FloatArray? = runCatching { mana.get() }.getOrNull()?.takeIf { it.size >= 2 && it[1] > 0f }

    fun present(): Boolean = read() != null

    fun current(): Int = read()?.get(0)?.toInt() ?: 0

    fun max(): Int = read()?.get(1)?.toInt() ?: 0

    /** Mana real, de 0.0 a 1.0. */
    fun percent(): Float {
        val s = read() ?: return 0f
        return (s[0] / s[1]).coerceIn(0f, 1f)
    }

    /** Mana animada: segue a real suavemente, pelo tempo e não pelo FPS. */
    fun shown(): Float {
        val target = percent()
        val now = System.currentTimeMillis()
        val dt = if (last == 0L) 0f else ((now - last) / 1000f).coerceAtMost(0.1f)
        last = now
        shown = if (shown < 0f) target else shown + (target - shown) * (1f - exp(-dt * 10f))
        return shown
    }
}
