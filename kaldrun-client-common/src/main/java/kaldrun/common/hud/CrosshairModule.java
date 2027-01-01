package kaldrun.common.hud;

import kaldrun.common.module.ClientModule;
import kaldrun.common.setting.BooleanSetting;
import kaldrun.common.setting.ChoiceSetting;
import kaldrun.common.setting.ColorSetting;
import kaldrun.common.setting.IntSetting;

/** Sustituye el dibujo de la mira. Sólo cambia su aspecto: no reacciona a otros jugadores. */
public final class CrosshairModule extends ClientModule {

    private final ChoiceSetting shape = add(new ChoiceSetting("shape", "cross", "cross", "t", "square", "dot"));
    private final IntSetting length = add(new IntSetting("length", 5, 1, 20, ""));
    private final IntSetting gap = add(new IntSetting("gap", 2, 0, 15, ""));
    private final IntSetting thickness = add(new IntSetting("thickness", 1, 1, 5, ""));
    private final BooleanSetting dot = add(new BooleanSetting("dot", false));
    private final ColorSetting color = add(new ColorSetting("color", 0xFFFFFFFF));
    private final BooleanSetting outline = add(new BooleanSetting("outline", true));
    private final BooleanSetting cooldown = add(new BooleanSetting("show_cooldown", true));

    public CrosshairModule() {
        super("crosshair", Category.PRACTICE);
    }

    /** @param attackStrength de 0 a 1, lo que Minecraft muestra en su propio indicador de ataque */
    public void render(HudCanvas canvas, int centerX, int centerY, float attackStrength) {
        if (outline.get()) {
            int alpha = (color.get() >>> 24) * 7 / 10;
            shape(canvas, centerX, centerY, 1, alpha << 24);
        }
        shape(canvas, centerX, centerY, 0, color.get());
        if (cooldown.get() && attackStrength < 1) {
            int y = centerY + gap.get() + length.get() + 6;
            canvas.fill(centerX - 8, y, 16, 2, 0x80000000);
            canvas.fill(centerX - 8, y, Math.round(16 * attackStrength), 2, color.get());
        }
    }

    /** @param grow 1 para dibujar el contorno, 0 para la mira */
    private void shape(HudCanvas canvas, int x, int y, int grow, int argb) {
        int t = thickness.get();
        int left = x - t / 2;
        int top = y - t / 2;
        int near = gap.get();
        int l = length.get();
        if (shape.is("square")) {
            int side = (near + l) * 2 + t;
            if (grow == 0) {
                frame(canvas, left - near - l, top - near - l, side, t, argb);
            } else {
                frame(canvas, left - near - l - 1, top - near - l - 1, side + 2, 1, argb);
                frame(canvas, left - near - l + t, top - near - l + t, side - t * 2, 1, argb);
            }
        } else if (!shape.is("dot")) {
            box(canvas, left - near - l, top, l, t, grow, argb);
            box(canvas, left + t + near, top, l, t, grow, argb);
            box(canvas, left, top + t + near, t, l, grow, argb);
            if (!shape.is("t")) {
                box(canvas, left, top - near - l, t, l, grow, argb);
            }
        }
        if (dot.get() || shape.is("dot")) {
            box(canvas, left, top, t, t, grow, argb);
        }
    }

    private static void box(HudCanvas canvas, int x, int y, int width, int height, int grow, int argb) {
        canvas.fill(x - grow, y - grow, width + grow * 2, height + grow * 2, argb);
    }

    /** Marco cuadrado sin solapar las esquinas, que se verían más oscuras con colores translúcidos. */
    private static void frame(HudCanvas canvas, int x, int y, int side, int t, int argb) {
        if (side <= t * 2) {
            return;
        }
        canvas.fill(x, y, side, t, argb);
        canvas.fill(x, y + side - t, side, t, argb);
        canvas.fill(x, y + t, t, side - t * 2, argb);
        canvas.fill(x + side - t, y + t, t, side - t * 2, argb);
    }
}
