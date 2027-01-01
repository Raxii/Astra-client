package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;
import kaldrun.common.setting.ChoiceSetting;

import java.util.List;

/** Armadura y objetos en las manos, con la durabilidad que les queda. */
public final class ArmorElement extends RowsElement {

    private static final int LOW = 0xFFFF9087;
    private static final int LOW_PERCENT = 15;

    private final ChoiceSetting durability = add(new ChoiceSetting("durability", "remaining", "remaining", "percent", "none"));
    private final BooleanSetting warning = add(new BooleanSetting("warn_low", true));

    public ArmorElement() {
        super("armor", Category.HUD, new HudPosition(2, 2, -4, -4));
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        for (GameView.Item item : game.equipment()) {
            String value = item.maxDamage() == 0 ? item.count() > 1 ? "x" + item.count() : ""
                    : switch (durability.get()) {
                        case "percent" -> item.percent() + "%";
                        case "none" -> "";
                        default -> Integer.toString(item.remaining());
                    };
            boolean low = warning.get() && item.maxDamage() > 0 && item.percent() <= LOW_PERCENT;
            out.add(new Row(item.stack(), false, value, low ? LOW : text.get()));
        }
    }
}
