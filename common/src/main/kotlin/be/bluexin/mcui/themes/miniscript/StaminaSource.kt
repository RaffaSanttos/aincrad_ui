package be.bluexin.mcui.themes.miniscript

import java.util.function.Supplier
import kotlin.math.exp

/**
 * Estamina mostrada pelo tema (barra fina embaixo da vida). Preenchida pela ponte com o Epic Fight,
 * no módulo forge: o [provider] devolve {atual, máxima} ou null quando não há estamina (mod ausente).
 */
object StaminaSource {
    @JvmField
    var provider: Supplier<FloatArray?> = Supplier { null }

    private var shown = -1f
    private var last = 0L

    private fun read(): FloatArray? = runCatching { provider.get() }.getOrNull()?.takeIf { it.size >= 2 && it[1] > 0f }

    fun present(): Boolean = read() != null

    /** Estamina real, de 0.0 a 1.0. */
    fun percent(): Float {
        val s = read() ?: return 0f
        return (s[0] / s[1]).coerceIn(0f, 1f)
    }

    /** Estamina animada: segue a real suavemente, pelo tempo e não pelo FPS. */
    fun shown(): Float {
        val target = percent()
        val now = System.currentTimeMillis()
        val dt = if (last == 0L) 0f else ((now - last) / 1000f).coerceAtMost(0.1f)
        last = now
        shown = if (shown < 0f) target else shown + (target - shown) * (1f - exp(-dt * 12f))
        return shown
    }
}
