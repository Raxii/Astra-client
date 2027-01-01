package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;

import java.util.Arrays;
import java.util.List;

/** Media y peor 1 % de los últimos fotogramas, medidos de verdad, y memoria en uso. */
public final class PerformanceElement extends RowsElement {

    private static final int SAMPLES = 1000;
    private static final long REFRESH = 500_000_000L;

    private final BooleanSetting memory = add(new BooleanSetting("show_memory", true));
    private final long[] frames = new long[SAMPLES];
    private int next;
    private int filled;
    private long last;
    private long refreshed;
    private int average;
    private int low;

    public PerformanceElement() {
        super("performance", Category.PRACTICE, new HudPosition(2, 1, -4, -60));
    }

    @Override
    public void update(GameView game) {
        long now = game.now();
        long elapsed = now - last;
        last = now;
        if (elapsed <= 0 || elapsed > 1_000_000_000L) {
            return; // primer fotograma o pausa: no representa el rendimiento
        }
        frames[next] = elapsed;
        next = (next + 1) % SAMPLES;
        filled = Math.min(filled + 1, SAMPLES);
        if (now - refreshed >= REFRESH) {
            refreshed = now;
            calculate();
        }
    }

    private void calculate() {
        long[] sorted = Arrays.copyOf(frames, filled);
        Arrays.sort(sorted);
        average = perSecond(Arrays.stream(sorted).average().orElse(0));
        int worst = Math.max(1, filled / 100);
        low = perSecond(Arrays.stream(sorted, filled - worst, filled).average().orElse(0));
    }

    private static int perSecond(double nanos) {
        return nanos == 0 ? 0 : (int) Math.round(1e9 / nanos);
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        out.add(row(texts.get("kaldrun.performance.average", average)));
        out.add(row(texts.get("kaldrun.performance.low", low)));
        if (memory.get()) {
            out.add(row(texts.get("kaldrun.performance.memory", game.usedMemory() >> 20, game.maxMemory() >> 20)));
        }
    }
}
