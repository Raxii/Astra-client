package kaldrun.launcher.ui;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import kaldrun.launcher.skin.SkinEditor;
import kaldrun.launcher.skin.SkinImage;
import kaldrun.launcher.skin.SkinModel;

import java.util.function.Consumer;

/** La textura en plano, ampliada, con las zonas del personaje delimitadas. */
final class SkinCanvas extends Canvas {

    static final int MIN_ZOOM = 6;
    static final int MAX_ZOOM = 20;

    private final SkinEditor editor;
    private final Runnable changed;
    private int zoom = 8;
    private int hoverX = -1;
    private int hoverY = -1;

    SkinCanvas(SkinEditor editor, Runnable changed, Consumer<String> status) {
        this.editor = editor;
        this.changed = changed;
        setZoom(zoom);
        setOnMousePressed(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                editor.begin();
                paint(e);
            }
        });
        setOnMouseDragged(e -> {
            hover(e);
            if (e.isPrimaryButtonDown()) {
                paint(e);
            }
        });
        setOnMouseReleased(e -> {
            editor.end();
            changed.run();
        });
        setOnMouseMoved(e -> {
            hover(e);
            SkinEditor.Spot spot = editor.spot(hoverX, hoverY);
            status.accept(spot == null ? "Zona sin uso" : spot.title());
            draw();
        });
        setOnMouseExited(e -> {
            hoverX = -1;
            status.accept("");
            draw();
        });
    }

    private void hover(MouseEvent e) {
        hoverX = (int) Math.floor(e.getX() / zoom);
        hoverY = (int) Math.floor(e.getY() / zoom);
    }

    private void paint(MouseEvent e) {
        editor.apply((int) Math.floor(e.getX() / zoom), (int) Math.floor(e.getY() / zoom));
        changed.run();
    }

    int zoom() {
        return zoom;
    }

    void setZoom(int value) {
        zoom = Math.clamp(value, MIN_ZOOM, MAX_ZOOM);
        setWidth(SkinImage.SIZE * zoom);
        setHeight(SkinImage.SIZE * zoom);
        draw();
    }

    /** El fondo de cuadros es neutro en los dos temas, para que los colores de la skin se aprecien igual. */
    void draw() {
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        for (SkinModel.Box box : SkinModel.boxes(editor.slim())) {
            for (SkinModel.Face face : box.faces()) {
                for (int y = face.y(); y < face.y() + face.height(); y++) {
                    for (int x = face.x(); x < face.x() + face.width(); x++) {
                        int argb = editor.image().get(x, y);
                        if (argb >>> 24 < 255) {
                            g.setFill((x + y) % 2 == 0 ? Color.gray(0.62) : Color.gray(0.52));
                            g.fillRect(x * zoom, y * zoom, zoom, zoom);
                        }
                        g.setFill(Color.rgb(argb >> 16 & 255, argb >> 8 & 255, argb & 255, (argb >>> 24) / 255.0));
                        g.fillRect(x * zoom, y * zoom, zoom, zoom);
                    }
                }
                g.setStroke(Color.gray(0.5));
                g.setLineWidth(1);
                g.strokeRect(face.x() * zoom + 0.5, face.y() * zoom + 0.5, face.width() * zoom - 1, face.height() * zoom - 1);
            }
        }
        if (hoverX >= 0) {
            int from = (editor.brush() - 1) / 2;
            int size = editor.tool() == SkinEditor.Tool.PENCIL || editor.tool() == SkinEditor.Tool.ERASER ? editor.brush() : 1;
            double x = (hoverX - (size == 1 ? 0 : from)) * zoom;
            double y = (hoverY - (size == 1 ? 0 : from)) * zoom;
            g.setStroke(Color.BLACK);
            g.strokeRect(x + 0.5, y + 0.5, size * zoom - 1, size * zoom - 1);
            g.setStroke(Color.WHITE);
            g.strokeRect(x + 1.5, y + 1.5, size * zoom - 3, size * zoom - 3);
        }
    }
}
