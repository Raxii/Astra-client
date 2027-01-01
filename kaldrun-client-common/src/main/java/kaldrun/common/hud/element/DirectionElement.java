package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudCanvas;
import kaldrun.common.hud.HudElement;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;
import kaldrun.common.setting.ColorSetting;

/** Brújula horizontal con los puntos cardinales. */
public final class DirectionElement extends HudElement {

    private static final String[] POINTS = {"s", "sw", "w", "nw", "n", "ne", "e", "se"};
    private static final int WIDTH = 150;
    /** Grados visibles de lado a lado. */
    private static final float SPAN = 180;

    private final ColorSetting marker = add(new ColorSetting("marker_color", 0xFFA08CF8));
    private final BooleanSetting degrees = add(new BooleanSetting("show_degrees", true));

    public DirectionElement() {
        super("direction", Category.HUD, new HudPosition(1, 0, 0, 4));
    }

    @Override
    public Size measure(HudCanvas canvas, GameView game, Texts texts) {
        return new Size(WIDTH, degrees.get() ? 25 : 15);
    }

    @Override
    protected void draw(HudCanvas canvas, GameView game, Texts texts, Size size) {
        float yaw = heading(game.yaw());
        for (int i = 0; i < 24; i++) {
            float offset = difference(i * 15, yaw);
            if (Math.abs(offset) >= SPAN / 2 - 5) {
                continue;
            }
            int x = Math.round(WIDTH / 2f + offset * WIDTH / SPAN);
            if (i % 3 == 0) {
                String name = texts.get("kaldrun.direction." + POINTS[i / 3]);
                canvas.text(name, x - canvas.textWidth(name) / 2, 4, text.get(), shadow.get());
            } else {
                canvas.fill(x, 6, 1, 4, text.get() & 0xFFFFFF | 0x80000000);
            }
        }
        canvas.fill(WIDTH / 2, 0, 1, 3, marker.get());
        if (degrees.get()) {
            String value = name(yaw, texts) + "  " + Math.round(compass(yaw)) % 360 + "°";
            canvas.text(value, (WIDTH - canvas.textWidth(value)) / 2, 15, marker.get(), shadow.get());
        }
    }

    private static String name(float yaw, Texts texts) {
        return texts.get("kaldrun.direction." + POINTS[Math.round(yaw / 45) % 8]);
    }

    /** De 0 a 360. */
    static float heading(float yaw) {
        return ((yaw % 360) + 360) % 360;
    }

    /** Rumbo de una brújula: 0 es norte. */
    static float compass(float yaw) {
        return heading(yaw + 180);
    }

    /** Diferencia más corta, entre -180 y 180. */
    static float difference(float to, float from) {
        return ((to - from) % 360 + 540) % 360 - 180;
    }
}
