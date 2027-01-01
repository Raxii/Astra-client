package kaldrun.common.hud;

import com.google.gson.JsonObject;
import kaldrun.common.module.ClientModule;
import kaldrun.common.setting.BooleanSetting;
import kaldrun.common.setting.ColorSetting;
import kaldrun.common.setting.IntSetting;

/** Módulo que dibuja algo que el jugador puede mover, cambiar de tamaño y colorear. */
public abstract class HudElement extends ClientModule {

    public record Size(int width, int height) {
        public static final Size EMPTY = new Size(0, 0);

        public boolean isEmpty() {
            return width == 0 || height == 0;
        }
    }

    protected static final int WHITE = 0xFFFFFFFF;

    public final IntSetting scale = add(new IntSetting("scale", 100, 50, 250, "%"));
    protected final ColorSetting text = add(new ColorSetting("text_color", WHITE));
    protected final ColorSetting background = add(new ColorSetting("background_color", 0x66101115));
    protected final BooleanSetting shadow = add(new BooleanSetting("shadow", true));
    private final HudPosition defaultPosition;
    private HudPosition position;

    protected HudElement(String id, Category category, HudPosition defaultPosition) {
        super(id, category);
        this.defaultPosition = defaultPosition;
        this.position = defaultPosition;
    }

    /** Tamaño sin escalar. Vacío si ahora no hay nada que mostrar. */
    public abstract Size measure(HudCanvas canvas, GameView game, Texts texts);

    /** Dibuja desde el origen, sin escalar. {@code size} es lo que acaba de devolver {@link #measure}. */
    protected abstract void draw(HudCanvas canvas, GameView game, Texts texts, Size size);

    /** Se llama una vez por fotograma si está activado, aunque la interfaz esté oculta. */
    public void update(GameView game) {
    }

    public final void render(HudCanvas canvas, GameView game, Texts texts, int screenWidth, int screenHeight) {
        Size size = measure(canvas, game, texts);
        if (size.isEmpty()) {
            return;
        }
        float factor = scale.get() / 100f;
        canvas.push();
        canvas.translate(position.x(scaled(size.width()), screenWidth), position.y(scaled(size.height()), screenHeight));
        canvas.scale(factor);
        if (background.get() >>> 24 != 0) {
            drawBackground(canvas, size);
        }
        draw(canvas, game, texts, size);
        canvas.pop();
    }

    protected void drawBackground(HudCanvas canvas, Size size) {
        canvas.fill(0, 0, size.width(), size.height(), background.get());
    }

    public final int scaled(int length) {
        return Math.round(length * scale.get() / 100f);
    }

    public final HudPosition position() {
        return position;
    }

    public final void moveTo(HudPosition position) {
        this.position = position;
    }

    @Override
    public void reset() {
        super.reset();
        position = defaultPosition;
    }

    @Override
    public JsonObject toJson() {
        JsonObject json = super.toJson();
        JsonObject at = new JsonObject();
        at.addProperty("horizontal", position.horizontal());
        at.addProperty("vertical", position.vertical());
        at.addProperty("dx", position.dx());
        at.addProperty("dy", position.dy());
        json.add("position", at);
        return json;
    }

    @Override
    public void fromJson(JsonObject json) {
        super.fromJson(json);
        try {
            JsonObject at = json.getAsJsonObject("position");
            position = new HudPosition(at.get("horizontal").getAsInt(), at.get("vertical").getAsInt(),
                    at.get("dx").getAsInt(), at.get("dy").getAsInt());
        } catch (RuntimeException e) {
            position = defaultPosition;
        }
    }
}
