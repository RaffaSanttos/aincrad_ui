package be.bluexin.mcui.forge.aincrad;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Animação de vida compartilhada (jogador e mobs): a barra segue a vida real suavemente,
 * e o dano recente fica marcado por um instante antes de escorrer.
 */
public final class HealthAnim {
    private static final long HOLD_NANOS = 600_000_000L; // marca do dano parada por 0,6 s
    private static final long FORGET_NANOS = 5_000_000_000L;

    public static final class State {
        public float shown, ghost;
        float lastTarget;
        long holdUntil, lastUpdate;
    }

    private static final Map<Integer, State> STATES = new HashMap<>();
    private static long lastCleanup;

    private HealthAnim() {}

    /** Atualiza (no máximo uma vez por frame por id) e devolve o estado. */
    public static State update(int id, float target) {
        long now = System.nanoTime();
        State s = STATES.get(id);
        if (s == null) {
            s = new State();
            s.shown = s.ghost = s.lastTarget = target;
            s.lastUpdate = now;
            STATES.put(id, s);
            cleanup(now);
            return s;
        }
        float dt = Math.min(0.1f, (now - s.lastUpdate) / 1_000_000_000f);
        if (dt <= 0.0005f && target == s.lastTarget) return s; // já atualizado neste frame
        s.lastUpdate = now;

        if (target < s.lastTarget - 0.0005f) s.holdUntil = now + HOLD_NANOS;
        s.lastTarget = target;
        s.shown += (target - s.shown) * Math.min(1f, dt * 12f);
        if (target > s.ghost) s.ghost = target;
        else if (now > s.holdUntil) s.ghost = Math.max(s.shown, s.ghost - dt * 0.6f);
        return s;
    }

    public static void reset(int id) {
        STATES.remove(id);
    }

    private static void cleanup(long now) {
        if (now - lastCleanup < FORGET_NANOS) return;
        lastCleanup = now;
        Iterator<State> it = STATES.values().iterator();
        while (it.hasNext()) if (now - it.next().lastUpdate > FORGET_NANOS) it.remove();
    }
}
