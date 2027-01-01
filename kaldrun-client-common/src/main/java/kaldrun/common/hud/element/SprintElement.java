package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;

import java.util.List;

/**
 * Activa la opción «Correr: alternar» que ya trae Minecraft e indica su estado. No envía pulsaciones ni cambia la
 * velocidad.
 */
public final class SprintElement extends RowsElement {

    private final BooleanSetting label = add(new BooleanSetting("show_state", true));

    public SprintElement() {
        super("toggle_sprint", Category.PRACTICE, new HudPosition(0, 2, 4, -4));
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        if (!label.get()) {
            return;
        }
        String state = game.sneaking() ? "sneaking" : game.sprintLocked() ? "locked" : game.sprinting() ? "sprinting" : null;
        if (state != null) {
            out.add(row(texts.get("kaldrun.sprint." + state)));
        }
    }
}
