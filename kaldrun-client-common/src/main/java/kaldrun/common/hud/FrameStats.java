package kaldrun.common.hud;

import com.google.gson.JsonObject;

/**
 * Mide cada fotograma desde que se entra en un mundo. Reparte los tiempos en intervalos de 0,1 ms: la memoria es fija
 * y registrar un fotograma cuesta unas pocas sumas, aunque la partida dure horas.
 */
public final class FrameStats {

    private static final int BUCKET = 100_000;
    private static final long SECOND = 1_000_000_000L;
    /** Lo que tarda el mundo en aparecer no representa la partida. */
    private static final long WARM_UP = 5 * SECOND;

    private final int[] histogram = new int[10_000];
    private long started;
    private long last;
    private long frames;
    private long total;
    private long window;
    private int windowFrames;
    private int minimum;

    public void reset() {
        java.util.Arrays.fill(histogram, 0);
        started = 0;
        last = 0;
        frames = 0;
        total = 0;
        window = 0;
        windowFrames = 0;
        minimum = 0;
    }

    public void frame(long now) {
        if (started == 0) {
            started = now;
        }
        long elapsed = now - last;
        last = now;
        if (now - started < WARM_UP || elapsed <= 0 || elapsed >= SECOND) {
            window = now; // arranque o pausa
            windowFrames = 0;
            return;
        }
        histogram[(int) (elapsed / BUCKET)]++;
        frames++;
        total += elapsed;
        windowFrames++;
        if (now - window >= SECOND) {
            int fps = (int) Math.round(windowFrames * 1e9 / (now - window));
            minimum = minimum == 0 ? fps : Math.min(minimum, fps);
            window = now;
            windowFrames = 0;
        }
    }

    /** Segundos medidos. Si es cero no hay ningún otro dato. */
    public long seconds() {
        return total / SECOND;
    }

    public int average() {
        return total == 0 ? 0 : (int) Math.round(frames * 1e9 / total);
    }

    /** El segundo con menos fotogramas. */
    public int minimum() {
        return minimum;
    }

    /** FPS que corresponden a la media del 1 % de fotogramas más lentos. */
    public int onePercentLow() {
        long wanted = Math.max(1, frames / 100);
        long left = wanted;
        double sum = 0;
        for (int i = histogram.length - 1; i >= 0 && left > 0; i--) {
            long taken = Math.min(left, histogram[i]);
            sum += taken * (i + 0.5);
            left -= taken;
        }
        return frames == 0 ? 0 : (int) Math.round(1e9 * wanted / (sum * BUCKET));
    }

    /** Media en milisegundos. */
    public double frameTime() {
        return frames == 0 ? 0 : total / 1e6 / frames;
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("format", 1);
        json.addProperty("seconds", seconds());
        json.addProperty("average", average());
        json.addProperty("minimum", minimum());
        json.addProperty("onePercentLow", onePercentLow());
        return json;
    }
}
