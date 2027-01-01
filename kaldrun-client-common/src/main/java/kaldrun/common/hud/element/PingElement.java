package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;

import java.util.List;

/** Latencia que el servidor informa en la lista de jugadores. Se oculta en mundos locales. */
public final class PingElement extends RowsElement {

    private static final int GOOD = 0xFF7BE0A2;
    private static final int MEDIUM = 0xFFF0BE6A;
    private static final int BAD = 0xFFFF9087;

    private final BooleanSetting coloured = add(new BooleanSetting("colour_by_value", true));

    public PingElement() {
        super("ping", Category.HUD, new HudPosition(0, 0, 4, 21));
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        int ping = game.ping();
        if (ping >= 0) {
            int color = !coloured.get() ? text.get() : ping < 80 ? GOOD : ping < 160 ? MEDIUM : BAD;
            out.add(new Row(null, false, ping + " ms", color));
        }
    }
}
