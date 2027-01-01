package kaldrun.common.ui;

import kaldrun.common.KaldrunClient;
import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudCanvas;
import kaldrun.common.hud.HudElement;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.module.ClientModule;

import java.util.ArrayList;
import java.util.List;

/** Mueve los elementos arrastrándolos y cambia su tamaño con la rueda. Se alinean entre sí y con la pantalla. */
public final class HudEditorScreen extends UiScreen {

    private static final int SNAP = 4;
    private static final int MARGIN = 4;

    private record Box(HudElement element, GameView game, int x, int y, int width, int height) {
    }

    private final KaldrunClient client;
    private final UiHost host;
    private final Hits hits = new Hits();
    private List<Box> boxes = List.of();
    private HudElement dragging;
    private int grabX;
    private int grabY;
    private int guideX = -1;
    private int guideY = -1;

    public HudEditorScreen(KaldrunClient client, UiHost host) {
        this.client = client;
        this.host = host;
    }

    @Override
    public void render(HudCanvas g, int mouseX, int mouseY) {
        hits.clear();
        g.fill(0, 0, width, height, 0x70000000);
        List<Box> current = new ArrayList<>();
        for (ClientModule module : client.modules.all()) {
            if (module.isEnabled() && module instanceof HudElement element) {
                GameView game = element.measure(g, host.game(), host).isEmpty() ? host.sample() : host.game();
                HudElement.Size size = element.measure(g, game, host);
                if (!size.isEmpty()) {
                    int w = element.scaled(size.width());
                    int h = element.scaled(size.height());
                    current.add(new Box(element, game, element.position().x(w, width), element.position().y(h, height), w, h));
                }
            }
        }
        boxes = current;
        Box hover = dragging == null ? at(mouseX, mouseY) : null;
        for (Box box : boxes) {
            box.element.render(g, box.game, host, width, height);
            outline(g, box, box == hover || box.element == dragging ? Palette.ACCENT : 0x60FFFFFF);
        }
        if (dragging != null) {
            if (guideX >= 0) {
                g.fill(guideX, 0, 1, height, Palette.ACCENT);
            }
            if (guideY >= 0) {
                g.fill(0, guideY, width, 1, Palette.ACCENT);
            }
            return;
        }
        String name = hover == null ? host.get(boxes.isEmpty() ? "kaldrun.editor.empty" : "kaldrun.editor.help")
                : host.get("kaldrun.module." + hover.element.id()) + "  " + hover.element.scale.get() + "%";
        int w = g.labelWidth(name, false) + 16;
        int y = height / 2 - 20;
        g.fill((width - w) / 2, y, w, 18, Palette.BACKGROUND);
        g.label(name, (width - w) / 2 + 8, y + 6, Palette.TEXT, false);
        if (hover == null) {
            String done = host.get("kaldrun.editor.done");
            int dw = g.labelWidth(done, true) + 20;
            g.fill((width - dw) / 2, y + 24, dw, 18, Palette.ACCENT);
            g.label(done, (width - dw) / 2 + 10, y + 30, Palette.ON_ACCENT, true);
            hits.button((width - dw) / 2, y + 24, dw, 18,
                    () -> host.open(new MenuScreen(client, host, MenuScreen.Tab.MODULES)));
        }
    }

    private static void outline(HudCanvas g, Box b, int color) {
        g.fill(b.x - 1, b.y - 1, b.width + 2, 1, color);
        g.fill(b.x - 1, b.y + b.height, b.width + 2, 1, color);
        g.fill(b.x - 1, b.y, 1, b.height, color);
        g.fill(b.x + b.width, b.y, 1, b.height, color);
    }

    private Box at(int x, int y) {
        for (int i = boxes.size() - 1; i >= 0; i--) {
            Box b = boxes.get(i);
            if (MenuScreen.inside(x, y, b.x, b.y, b.width, b.height)) {
                return b;
            }
        }
        return null;
    }

    @Override
    public void click(int x, int y, int button) {
        Box box = at(x, y);
        if (box == null) {
            hits.click(x, y, button);
        } else if (button == 1) {
            box.element.setEnabled(false);
        } else {
            dragging = box.element;
            grabX = x - box.x;
            grabY = y - box.y;
        }
    }

    @Override
    public void drag(int mouseX, int mouseY) {
        Box box = boxes.stream().filter(b -> b.element == dragging).findFirst().orElse(null);
        if (box == null) {
            return;
        }
        List<Integer> columns = new ArrayList<>(List.of(MARGIN, width / 2, width - MARGIN));
        List<Integer> rows = new ArrayList<>(List.of(MARGIN, height / 2, height - MARGIN));
        for (Box other : boxes) {
            if (other != box) {
                columns.addAll(List.of(other.x, other.x + other.width));
                rows.addAll(List.of(other.y, other.y + other.height));
            }
        }
        int[] x = snap(mouseX - grabX, box.width, columns);
        int[] y = snap(mouseY - grabY, box.height, rows);
        guideX = x[1];
        guideY = y[1];
        int left = Math.max(0, Math.min(width - box.width, x[0]));
        int top = Math.max(0, Math.min(height - box.height, y[0]));
        box.element.moveTo(HudPosition.at(left, top, box.width, box.height, width, height));
    }

    /**
     * Ajusta el borde inicial, el centro o el final a la línea más cercana.
     *
     * @return posición y línea usada, o -1 si no hay ninguna cerca
     */
    static int[] snap(int position, int size, List<Integer> lines) {
        int best = SNAP + 1;
        int[] result = {position, -1};
        for (int line : lines) {
            for (int edge : new int[] {0, size / 2, size}) {
                int distance = Math.abs(position + edge - line);
                if (distance < best) {
                    best = distance;
                    result = new int[] {line - edge, line};
                }
            }
        }
        return result;
    }

    @Override
    public void release() {
        dragging = null;
        guideX = -1;
        guideY = -1;
    }

    @Override
    public void scroll(int x, int y, double amount) {
        Box box = at(x, y);
        if (box != null) {
            box.element.scale.set(box.element.scale.get() + (int) Math.signum(amount) * 5);
        }
    }

    @Override
    public void closed() {
        try {
            client.presets.save();
        } catch (Exception e) {
            host.warn("No se pudo guardar el HUD", e);
        }
    }
}
