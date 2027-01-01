package kaldrun.common.hud.element;

import kaldrun.common.hud.ClickCounter;
import kaldrun.common.hud.GameView;
import kaldrun.common.hud.GameView.Key;
import kaldrun.common.hud.HudCanvas;
import kaldrun.common.hud.HudElement;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;
import kaldrun.common.setting.ChoiceSetting;
import kaldrun.common.setting.ColorSetting;
import kaldrun.common.setting.Colors;
import kaldrun.common.setting.IntSetting;

/** Teclas de movimiento y botones del ratón que se están pulsando. */
public final class KeystrokesElement extends HudElement {

    private static final int KEY = 20;
    private static final int GAP = 2;
    private static final int WIDTH = KEY * 3 + GAP * 2;
    private static final int BAR = 12;

    private static final int DARK = 0xFF101115;

    private final ChoiceSetting rgb = add(new ChoiceSetting("rgb", "rgb_wave", "rgb_wave", "rgb_together", "off"));
    private final IntSetting rgbSpeed = add(new IntSetting("rgb_speed", 4, 1, 10, ""));
    private final ColorSetting pressedBackground = add(new ColorSetting("pressed_background", 0xCCFFFFFF));
    private final ColorSetting pressedText = add(new ColorSetting("pressed_text", 0xFF171923));
    private final BooleanSetting mouse = add(new BooleanSetting("show_mouse", true));
    private final BooleanSetting clicks = add(new BooleanSetting("show_cps", true));
    private final BooleanSetting space = add(new BooleanSetting("show_space", true));
    private final ClickCounter left;
    private final ClickCounter right;

    public KeystrokesElement(ClickCounter left, ClickCounter right) {
        super("keystrokes", Category.PRACTICE, new HudPosition(0, 0, 4, 106));
        this.left = left;
        this.right = right;
    }

    @Override
    public Size measure(HudCanvas canvas, GameView game, Texts texts) {
        int height = KEY * 2 + GAP;
        height += mouse.get() ? KEY + GAP : 0;
        height += space.get() ? BAR + GAP : 0;
        return new Size(WIDTH, height);
    }

    @Override
    protected void drawBackground(HudCanvas canvas, Size size) {
        // Cada tecla dibuja el suyo.
    }

    @Override
    protected void draw(HudCanvas canvas, GameView game, Texts texts, Size size) {
        key(canvas, game, Key.FORWARD, KEY + GAP, 0, KEY, KEY);
        int y = KEY + GAP;
        key(canvas, game, Key.LEFT, 0, y, KEY, KEY);
        key(canvas, game, Key.BACK, KEY + GAP, y, KEY, KEY);
        key(canvas, game, Key.RIGHT, (KEY + GAP) * 2, y, KEY, KEY);
        y += KEY + GAP;
        if (mouse.get()) {
            int half = (WIDTH - GAP) / 2;
            button(canvas, game, Key.ATTACK, "LMB", left, 0, y, half);
            button(canvas, game, Key.USE, "RMB", right, half + GAP, y, half);
            y += KEY + GAP;
        }
        if (space.get()) {
            int color = plate(canvas, game, Key.JUMP, 0, y, WIDTH, BAR);
            canvas.fill(WIDTH / 2 - 10, y + BAR / 2, 20, 1, color);
        }
    }

    private void key(HudCanvas canvas, GameView game, Key key, int x, int y, int width, int height) {
        int color = plate(canvas, game, key, x, y, width, height);
        String name = game.keyName(key);
        center(canvas, name.length() > 3 ? name.substring(0, 3) : name, x, y + (height - 8) / 2, width, color);
    }

    private void button(HudCanvas canvas, GameView game, Key key, String name, ClickCounter counter, int x, int y, int width) {
        int color = plate(canvas, game, key, x, y, width, KEY);
        int count = counter.count(game.now());
        if (!clicks.get() || count == 0) {
            center(canvas, name, x, y + 6, width, color);
            return;
        }
        center(canvas, name, x, y + 2, width, color);
        center(canvas, Integer.toString(count), x, y + 11, width, color);
    }

    /** @return color del texto que va encima */
    private int plate(HudCanvas canvas, GameView game, Key key, int x, int y, int width, int height) {
        boolean pressed = game.pressed(key);
        if (!rgb.is("off")) {
            int color = rainbow(game.now(), x + width / 2, y + height / 2);
            canvas.fill(x, y, width, height, pressed ? color : background.get());
            if (!pressed) {
                canvas.fill(x, y, width, 1, color);
                canvas.fill(x, y + height - 1, width, 1, color);
                canvas.fill(x, y + 1, 1, height - 2, color);
                canvas.fill(x + width - 1, y + 1, 1, height - 2, color);
            }
            return pressed ? DARK : color;
        }
        canvas.fill(x, y, width, height, pressed ? pressedBackground.get() : background.get());
        return pressed ? pressedText.get() : text.get();
    }

    /** En onda, el color avanza en diagonal por el teclado. */
    private int rainbow(long now, int x, int y) {
        long cycle = 20_000_000_000L / rgbSpeed.get();
        float hue = (float) Math.floorMod(now, cycle) / cycle;
        if (rgb.is("rgb_wave")) {
            hue += 1 - (x + y) / (WIDTH * 2.2f);
        }
        return Colors.argb(hue % 1, 0.72f, 1, 1);
    }

    private void center(HudCanvas canvas, String value, int x, int y, int width, int color) {
        // La sombra de Minecraft ensucia el texto oscuro sobre una tecla clara.
        boolean dark = (color & 0xFF) + (color >> 8 & 0xFF) + (color >> 16 & 0xFF) < 384;
        canvas.text(value, x + (width - canvas.textWidth(value) + 1) / 2, y, color, shadow.get() && !dark);
    }
}
