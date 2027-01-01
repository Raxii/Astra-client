package kaldrun.common.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Zonas activas del último fotograma: lo que se ve es exactamente lo que se puede pulsar. */
final class Hits {

    private record Area(int x, int y, int width, int height, IntConsumer click, Consumer<Float> drag) {
        boolean contains(int px, int py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    private final List<Area> areas = new ArrayList<>();
    private Area dragging;
    private int clipTop = Integer.MIN_VALUE;
    private int clipBottom = Integer.MAX_VALUE;

    void clear() {
        areas.clear();
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
    }

    /** Ignora la parte que quede fuera de una lista desplazable. */
    void clip(int top, int bottom) {
        clipTop = top;
        clipBottom = bottom;
    }

    void unclip() {
        clip(Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    void button(int x, int y, int width, int height, Runnable action) {
        button(x, y, width, height, b -> action.run());
    }

    /** @param action recibe el botón del ratón: 0 izquierdo, 1 derecho */
    void button(int x, int y, int width, int height, IntConsumer action) {
        add(x, y, width, height, action, null);
    }

    /** @param action recibe la posición horizontal, de 0 a 1 */
    void slider(int x, int y, int width, int height, Consumer<Float> action) {
        add(x, y, width, height, null, action);
    }

    private void add(int x, int y, int width, int height, IntConsumer click, Consumer<Float> drag) {
        int top = Math.max(y, clipTop);
        int bottom = Math.min(y + height, clipBottom);
        if (bottom > top) {
            areas.add(new Area(x, top, width, bottom - top, click, drag));
        }
    }

    boolean click(int x, int y, int button) {
        for (int i = areas.size() - 1; i >= 0; i--) {
            Area area = areas.get(i);
            if (area.contains(x, y)) {
                if (area.drag != null) {
                    dragging = area;
                    drag(x);
                } else {
                    area.click.accept(button);
                }
                return true;
            }
        }
        return false;
    }

    void drag(int x) {
        if (dragging != null) {
            dragging.drag.accept(Math.max(0, Math.min(1, (x - dragging.x) / (float) (dragging.width - 1))));
        }
    }

    void release() {
        dragging = null;
    }

    boolean isDragging() {
        return dragging != null;
    }
}
