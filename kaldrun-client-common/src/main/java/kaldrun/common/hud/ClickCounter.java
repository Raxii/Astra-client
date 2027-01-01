package kaldrun.common.hud;

import java.util.ArrayDeque;
import java.util.Deque;

/** Cuenta pulsaciones reales durante el último segundo. Nunca las genera. */
public final class ClickCounter {

    private static final long SECOND = 1_000_000_000L;

    private final Deque<Long> clicks = new ArrayDeque<>();

    public void click(long now) {
        clicks.addLast(now);
        count(now);
    }

    public int count(long now) {
        while (!clicks.isEmpty() && now - clicks.peekFirst() >= SECOND) {
            clicks.removeFirst();
        }
        return clicks.size();
    }
}
