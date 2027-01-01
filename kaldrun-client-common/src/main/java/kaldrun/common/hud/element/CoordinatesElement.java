package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;

import java.util.List;

public final class CoordinatesElement extends RowsElement {

    private final BooleanSetting oneLine = add(new BooleanSetting("one_line", false));
    private final BooleanSetting biome = add(new BooleanSetting("show_biome", true));

    public CoordinatesElement() {
        super("coordinates", Category.HUD, new HudPosition(0, 0, 4, 55));
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        long x = (long) Math.floor(game.x());
        long y = (long) Math.floor(game.y());
        long z = (long) Math.floor(game.z());
        if (oneLine.get()) {
            out.add(row(x + ", " + y + ", " + z));
        } else {
            out.add(row("X " + x));
            out.add(row("Y " + y));
            out.add(row("Z " + z));
        }
        if (biome.get() && !game.biome().isEmpty()) {
            out.add(row(game.biome()));
        }
    }
}
