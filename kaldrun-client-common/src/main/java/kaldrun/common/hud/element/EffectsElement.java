package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.BooleanSetting;

import java.util.List;

/** Efectos de poción activos en el propio jugador. */
public final class EffectsElement extends RowsElement {

    private static final int ENDING = 0xFFFF9087;
    private static final int ENDING_TICKS = 200;

    /** Lo lee la parte de Minecraft para no mostrar los efectos dos veces. */
    public final BooleanSetting hideVanilla = add(new BooleanSetting("hide_vanilla", true));
    private final BooleanSetting names = add(new BooleanSetting("show_names", true));

    public EffectsElement() {
        super("effects", Category.HUD, new HudPosition(2, 0, -4, 4));
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        for (GameView.Effect effect : game.effects()) {
            String time = effect.ticks() < 0 ? "∞" : time(effect.ticks() / 20);
            String name = names.get() ? effect.name() + (effect.level() > 1 ? " " + effect.level() : "") + "  " : "";
            boolean ending = effect.ticks() >= 0 && effect.ticks() < ENDING_TICKS;
            out.add(new Row(effect.icon(), true, name + time, ending ? ENDING : text.get()));
        }
    }

    static String time(long seconds) {
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }
}
