package kaldrun.common.hud.element;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.RowsElement;
import kaldrun.common.hud.Texts;
import kaldrun.common.setting.ColorSetting;
import kaldrun.common.setting.IntSetting;

import java.util.List;
import java.util.stream.Stream;

/**
 * Cronómetro de partida con avisos configurables. Lo inicia el jugador con una tecla: no lee el chat ni el marcador,
 * y los minutos iniciales son orientativos porque cada servidor tiene los suyos.
 */
public final class GameTimerElement extends RowsElement {

    private static final long SECOND = 1_000_000_000L;

    private final ColorSetting eventColor = add(new ColorSetting("event_color", 0xFFB3A3FA));
    private final List<IntSetting> events = Stream.of(event("diamond_2", 6), event("emerald_2", 12),
            event("diamond_3", 18), event("emerald_3", 24), event("beds", 30)).map(this::add).toList();
    private Long started;

    public GameTimerElement() {
        super("game_timer", Category.BEDWARS, new HudPosition(2, 1, -4, -60));
    }

    /** Cero desactiva el aviso. */
    private static IntSetting event(String id, int minutes) {
        return new IntSetting("event_" + id, minutes, 0, 60, " min");
    }

    /** Inicia el cronómetro o lo detiene si ya corría. */
    public void toggle(long now) {
        started = started == null ? now : null;
    }

    @Override
    protected void rows(GameView game, Texts texts, List<Row> out) {
        if (started == null) {
            return;
        }
        long elapsed = (game.now() - started) / SECOND;
        out.add(row(texts.get("kaldrun.timer.elapsed", EffectsElement.time(elapsed))));
        for (IntSetting event : events) {
            long left = event.get() * 60L - elapsed;
            if (left > 0) {
                out.add(new Row(null, false, texts.get("kaldrun.timer.event",
                        texts.get("kaldrun.setting." + event.id()), EffectsElement.time(left)), eventColor.get()));
                return;
            }
        }
    }
}
