package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;

import java.util.List;

/** Fotogramas por segundo que mide el propio Minecraft. */
public final class FpsElement extends RowsElement {

    public FpsElement() {
        super("fps", Category.HUD, new HudPosition(0, 0, 4, 4));
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        out.add(row(game.fps() + " FPS"));
    }
}
