package kaldrun.launcher.ui;

import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;

/** Isotipo: una A cuyo hueco ocupa una estrella. Retícula de 32 x 32. Ver docs/IDENTIDAD.md. */
final class Logo {

    static final String LETTER = "M16 4 L30 28 H24.4 L16 13.6 L7.6 28 H2 Z";
    static final String BODY = "M16 19.6 L17.2 22.6 L20.2 23.8 L17.2 25 L16 28 L14.8 25 L11.8 23.8 L14.8 22.6 Z";
    private static final int GRID = 32;

    private Logo() {
    }

    /** Toma los colores del tema activo. */
    static StackPane mark(double size) {
        SVGPath letter = path(LETTER, "logo-letter");
        SVGPath body = path(BODY, "logo-body");
        Group shapes = new Group(new Rectangle(GRID, GRID, Color.TRANSPARENT), letter, body);
        shapes.getTransforms().add(new Scale(size / GRID, size / GRID));
        StackPane mark = new StackPane(new Group(shapes));
        mark.setMinSize(size, size);
        mark.setMaxSize(size, size);
        return mark;
    }

    /** Icono de ventana: el isotipo sobre una placa del color de acento. */
    static Image icon(int size) {
        Rectangle plate = new Rectangle(GRID, GRID, Color.web("#7665D8"));
        plate.setArcWidth(13);
        plate.setArcHeight(13);
        SVGPath letter = path(LETTER, "");
        letter.setFill(Color.WHITE);
        SVGPath body = path(BODY, "");
        body.setFill(Color.web("#D9D2FF"));
        Group shapes = new Group(letter, body);
        shapes.getTransforms().addAll(new Scale(0.66, 0.66, 16, 16));
        Group all = new Group(plate, shapes);
        all.getTransforms().add(new Scale((double) size / GRID, (double) size / GRID));
        Image drawn = new Scene(new Group(all), size, size, Color.TRANSPARENT).snapshot(null);
        // JavaFX ignora sin avisar los iconos con el formato de una captura; WritableImage usa uno admitido.
        WritableImage icon = new WritableImage(size, size);
        icon.getPixelWriter().setPixels(0, 0, size, size, drawn.getPixelReader(), 0, 0);
        return icon;
    }

    private static SVGPath path(String content, String style) {
        SVGPath path = new SVGPath();
        path.setContent(content);
        if (!style.isEmpty()) {
            path.getStyleClass().add(style);
        }
        return path;
    }
}
