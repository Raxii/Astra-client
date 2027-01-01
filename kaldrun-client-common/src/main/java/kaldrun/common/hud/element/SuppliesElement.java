package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.GameView.Supply;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Cuenta objetos del propio inventario. Sirve para los recursos de BedWars y los suministros de SkyWars. */
public final class SuppliesElement extends RowsElement {

    private final Map<Supply, BooleanSetting> shown = new LinkedHashMap<>();
    private final BooleanSetting hideEmpty = add(new BooleanSetting("hide_empty", true));

    public SuppliesElement(String id, Category category, HudPosition position, Supply... supplies) {
        super(id, category, position);
        for (Supply supply : supplies) {
            shown.put(supply, add(new BooleanSetting("show_" + supply.name().toLowerCase(Locale.ROOT), true)));
        }
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        shown.forEach((supply, show) -> {
            int count = game.count(supply);
            if (show.get() && (count > 0 || !hideEmpty.get())) {
                out.add(new Row(game.icon(supply), false, Integer.toString(count), text.get()));
            }
        });
    }
}
