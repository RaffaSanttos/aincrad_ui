package be.bluexin.mcui.themes.miniscript

import be.bluexin.mcui.config.OptionCore

/**
 * Animação de vida (jogador e mobs), igual à do Aincrad UI: a barra segue a vida real suavemente,
 * e o dano recente fica marcado em vermelho por um instante antes de escorrer.
 * Desligada pela opção "Smooth Health", a barra mostra a vida real.
 */
object HealthAnim {
    private const val HOLD_NANOS = 600_000_000L // marca do dano parada por 0,6 s
    private const val FORGET_NANOS = 5_000_000_000L

    class State(var shown: Float, var ghost: Float, internal var lastTarget: Float, internal var lastUpdate: Long) {
        internal var holdUntil = 0L
    }

    private val states = HashMap<Int, State>()
    private var lastCleanup = 0L

    /** Atualiza (no máximo uma vez por frame por id) e devolve o estado. */
    @JvmStatic
    fun update(id: Int, target: Float): State {
        if (!OptionCore.SMOOTH_HEALTH.isEnabled) return State(target, target, target, 0L)
        val now = System.nanoTime()
        val s = states[id] ?: return State(target, target, target, now).also {
            states[id] = it
            cleanup(now)
        }
        val dt = minOf(0.1f, (now - s.lastUpdate) / 1_000_000_000f)
        if (dt <= 0.0005f && target == s.lastTarget) return s // já atualizado neste frame
        s.lastUpdate = now

        if (target < s.lastTarget - 0.0005f) s.holdUntil = now + HOLD_NANOS
        s.lastTarget = target
        s.shown += (target - s.shown) * minOf(1f, dt * 12f)
        if (target > s.ghost) s.ghost = target
        else if (now > s.holdUntil) s.ghost = maxOf(s.shown, s.ghost - dt * 0.6f)
        return s
    }

    private fun cleanup(now: Long) {
        if (now - lastCleanup < FORGET_NANOS) return
        lastCleanup = now
        states.values.removeIf { now - it.lastUpdate > FORGET_NANOS }
    }
}
