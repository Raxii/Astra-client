package kaldrun.common.setting;

/** Conversión entre ARGB y tono, saturación, brillo y opacidad, todos de 0 a 1. */
public final class Colors {

    private Colors() {
    }

    public static int argb(float hue, float saturation, float brightness, float alpha) {
        float h = hue * 6 % 6;
        float c = brightness * saturation;
        float x = c * (1 - Math.abs(h % 2 - 1));
        float m = brightness - c;
        float r = h < 1 || h >= 5 ? c : h < 2 || h >= 4 ? x : 0;
        float g = h < 1 ? x : h < 3 ? c : h < 4 ? x : 0;
        float b = h < 2 ? 0 : h < 3 ? x : h < 5 ? c : x;
        return channel(alpha) << 24 | channel(r + m) << 16 | channel(g + m) << 8 | channel(b + m);
    }

    private static int channel(float value) {
        return Math.round(Math.max(0, Math.min(1, value)) * 255);
    }

    public static float[] hsba(int argb) {
        float r = (argb >> 16 & 255) / 255f;
        float g = (argb >> 8 & 255) / 255f;
        float b = (argb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float delta = max - Math.min(r, Math.min(g, b));
        float hue = delta == 0 ? 0 : max == r ? (g - b) / delta % 6 : max == g ? (b - r) / delta + 2 : (r - g) / delta + 4;
        return new float[] {(hue / 6 + 1) % 1, max == 0 ? 0 : delta / max, max, (argb >>> 24) / 255f};
    }
}
