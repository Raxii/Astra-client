package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;

import java.util.List;
import java.util.Locale;

/** Vida, absorción, hambre y armadura del propio jugador, en números. */
public final class StatusElement extends RowsElement {

    private static final int LOW = 0xFFFF9087;
    private static final int ABSORPTION = 0xFFF0BE6A;

    private final BooleanSetting food = add(new BooleanSetting("show_food", true));
    private final BooleanSetting armor = add(new BooleanSetting("show_armor", true));

    public StatusElement() {
        super("player_status", Category.SKYWARS, new HudPosition(1, 2, 145, -4));
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        boolean low = game.health() <= game.maxHealth() * 0.3f;
        out.add(new Row(null, false, texts.get("kaldrun.status.health", number(game.health()), number(game.maxHealth())),
                low ? LOW : text.get()));
        if (game.absorption() > 0) {
            out.add(new Row(null, false, texts.get("kaldrun.status.absorption", number(game.absorption())), ABSORPTION));
        }
        if (food.get()) {
            out.add(row(texts.get("kaldrun.status.food", game.food())));
        }
        if (armor.get()) {
            out.add(row(texts.get("kaldrun.status.armor", game.armor())));
        }
    }

    private static String number(float value) {
        return value == (int) value ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.1f", value);
    }
}
