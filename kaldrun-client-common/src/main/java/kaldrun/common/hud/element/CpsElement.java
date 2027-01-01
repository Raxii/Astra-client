package kaldrun.common.hud.element;

import kaldrun.common.hud.ClickCounter;
import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.ChoiceSetting;

import java.util.List;

/** Clics por segundo de cada botón del ratón. */
public final class CpsElement extends RowsElement {

    private final ChoiceSetting buttons = add(new ChoiceSetting("buttons", "both", "both", "left", "right"));
    private final ClickCounter left;
    private final ClickCounter right;

    public CpsElement(ClickCounter left, ClickCounter right) {
        super("cps", Category.PRACTICE, new HudPosition(0, 0, 4, 38));
        this.left = left;
        this.right = right;
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        long now = game.now();
        out.add(row(switch (buttons.get()) {
            case "left" -> left.count(now) + " CPS";
            case "right" -> right.count(now) + " CPS";
            default -> left.count(now) + " | " + right.count(now) + " CPS";
        }));
    }
}
