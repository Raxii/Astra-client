package kaldrun.launcher.skin;

import kaldrun.launcher.skin.SkinModel.Box;
import kaldrun.launcher.skin.SkinModel.Face;

import java.util.ArrayDeque;
import java.util.Deque;

/** Herramientas de dibujo con deshacer y rehacer. Sólo cambia los píxeles que se ven en el personaje. */
public final class SkinEditor {

    public enum Tool { PENCIL, ERASER, FILL, PICKER }

    /** Zona de la textura bajo el cursor. */
    public record Spot(Box box, Face face) {
        public String title() {
            return box.part().title + ", " + face.side().title + (box.outer() ? ", capa exterior" : "");
        }
    }

    private static final int MAX_UNDO = 200;

    private final Deque<SkinImage> undo = new ArrayDeque<>();
    private final Deque<SkinImage> redo = new ArrayDeque<>();
    private SkinImage image;
    private SkinImage beforeStroke;
    private boolean slim;
    private Tool tool = Tool.PENCIL;
    private int color = 0xFF5B4FB8;
    private int brush = 1;

    public SkinEditor(SkinImage image, boolean slim) {
        this.image = image.copy();
        this.slim = slim;
    }

    public SkinImage image() {
        return image;
    }

    public boolean slim() {
        return slim;
    }

    public void setSlim(boolean slim) {
        this.slim = slim;
    }

    public Tool tool() {
        return tool;
    }

    public void setTool(Tool tool) {
        this.tool = tool;
    }

    public int color() {
        return color;
    }

    /** Siempre opaco: los grados intermedios de transparencia no se ven igual en todas las versiones. */
    public void setColor(int rgb) {
        color = 0xFF000000 | rgb;
    }

    public int brush() {
        return brush;
    }

    public void setBrush(int size) {
        brush = Math.clamp(size, 1, 4);
    }

    /** Nulo fuera de las zonas que usa el modelo. */
    public Spot spot(int x, int y) {
        for (Box box : SkinModel.boxes(slim)) {
            for (Face face : box.faces()) {
                if (face.contains(x, y)) {
                    return new Spot(box, face);
                }
            }
        }
        return null;
    }

    /** Empieza un trazo: todo lo que se pinte hasta {@link #end} se deshace de una vez. */
    public void begin() {
        beforeStroke = image.copy();
    }

    public void end() {
        if (beforeStroke != null && !beforeStroke.equals(image)) {
            push(undo, beforeStroke);
            redo.clear();
        }
        beforeStroke = null;
    }

    public void apply(int x, int y) {
        Spot spot = spot(x, y);
        if (spot == null) {
            return;
        }
        switch (tool) {
            case PICKER -> {
                if (image.get(x, y) >>> 24 != 0) {
                    setColor(image.get(x, y));
                }
            }
            case FILL -> fill(spot, x, y);
            case PENCIL, ERASER -> {
                int from = (brush - 1) / 2;
                for (int py = y - from; py < y - from + brush; py++) {
                    for (int px = x - from; px < x - from + brush; px++) {
                        if (spot.face().contains(px, py)) { // sin saltar a otra cara, que en el modelo está en otro sitio
                            paint(spot, px, py);
                        }
                    }
                }
            }
        }
    }

    /** La capa interior no puede ser transparente: Minecraft la mostraría negra. */
    public boolean canErase(Spot spot) {
        return spot.box().outer();
    }

    private void paint(Spot spot, int x, int y) {
        if (tool != Tool.ERASER) {
            image.set(x, y, color);
        } else if (canErase(spot)) {
            image.set(x, y, 0);
        }
    }

    private void fill(Spot spot, int x, int y) {
        int old = image.get(x, y);
        if (old == color) {
            return;
        }
        Deque<int[]> pending = new ArrayDeque<>();
        pending.add(new int[] {x, y});
        while (!pending.isEmpty()) {
            int[] p = pending.pop();
            if (spot.face().contains(p[0], p[1]) && image.get(p[0], p[1]) == old) {
                image.set(p[0], p[1], color);
                pending.push(new int[] {p[0] + 1, p[1]});
                pending.push(new int[] {p[0] - 1, p[1]});
                pending.push(new int[] {p[0], p[1] + 1});
                pending.push(new int[] {p[0], p[1] - 1});
            }
        }
    }

    /** Sustituye la imagen entera, por ejemplo por una versión anterior. También se puede deshacer. */
    public void replace(SkinImage next) {
        begin();
        image = next.copy();
        end();
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void undo() {
        if (canUndo()) {
            push(redo, image);
            image = undo.pop();
        }
    }

    public void redo() {
        if (canRedo()) {
            push(undo, image);
            image = redo.pop();
        }
    }

    private static void push(Deque<SkinImage> stack, SkinImage image) {
        stack.push(image);
        if (stack.size() > MAX_UNDO) {
            stack.removeLast();
        }
    }
}
