package kaldrun.common.hud;

import java.util.ArrayList;
import java.util.List;

/** Elemento formado por filas de texto, con un icono opcional a la izquierda. */
public abstract class RowsElement extends HudElement {

    /** @param icon nulo si la fila es sólo texto */
    public record Row(Object icon, boolean effect, String text, int color) {
    }

    private static final int PADDING = 3;
    private static final int ICON = 18;

    private List<Row> rows = List.of();

    protected RowsElement(String id, Category category, HudPosition defaultPosition) {
        super(id, category, defaultPosition);
    }

    protected abstract void rows(GameView game, Texts texts, List<Row> out);

    protected final Row row(String value) {
        return new Row(null, false, value, text.get());
    }

    @Override
    public Size measure(HudCanvas canvas, GameView game, Texts texts) {
        List<Row> current = new ArrayList<>();
        rows(game, texts, current);
        rows = current;
        if (current.isEmpty()) {
            return Size.EMPTY;
        }
        int width = 0;
        int height = PADDING * 2 - 1;
        for (Row row : current) {
            width = Math.max(width, width(canvas, row));
            height += height(row);
        }
        return new Size(width + PADDING * 2, height);
    }

    @Override
    protected void draw(HudCanvas canvas, GameView game, Texts texts, Size size) {
        int y = PADDING;
        boolean right = position().horizontal() == 2;
        for (Row row : rows) {
            int x = right ? size.width() - PADDING - width(canvas, row) : PADDING;
            if (row.icon() != null) {
                if (row.effect()) {
                    canvas.effect(row.icon(), x, y - 1);
                } else {
                    canvas.item(row.icon(), x, y);
                }
                x += ICON + 2;
            }
            canvas.text(row.text(), x, y + (height(row) - HudCanvas.LINE) / 2, row.color(), shadow.get());
            y += height(row);
        }
    }

    private static int width(HudCanvas canvas, Row row) {
        return canvas.textWidth(row.text()) + (row.icon() == null ? 0 : ICON + 2);
    }

    private static int height(Row row) {
        return row.icon() == null ? HudCanvas.LINE + 1 : ICON;
    }
}
