import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/** Dibuja las texturas del menú del juego. Ver docs/IDENTIDAD.md para ejecutarlo. Argumento: carpeta de salida. */
public class GenerateGameTextures {

    /** Mismo orden que kaldrun.common.hud.HudCanvas.Icon. Retícula de 20 x 20. */
    private static final String[] ICONS = {
            "M3.5 3.5 H8.7 V8.7 H3.5 Z M11.3 3.5 H16.5 V8.7 H11.3 Z M3.5 11.3 H8.7 V16.5 H3.5 Z M11.3 11.3 H16.5 V16.5 H11.3 Z",
            "M3.5 5 H10 M14 5 H16.5 M3.5 10 H6 M10 10 H16.5 M3.5 15 H11 M15 15 H16.5 M12 3.3 V6.7 M8 8.3 V11.7 M13 13.3 V16.7",
            "M10 3 L11.7 8.3 L17 10 L11.7 11.7 L10 17 L8.3 11.7 L3 10 L8.3 8.3 Z M15.6 3.4 V6 M14.3 4.7 H16.9",
            "M10 2.8 A2 2 0 1 0 10 6.8 A2 2 0 1 0 10 2.8 Z M4 6 L7.6 8.8 H12.4 L16 6 M10 8.8 V12.4 M10 12.4 L7 17 M10 12.4 L13 17",
            "M3 4 H17 V13.2 H3 Z M7 16.6 H13 M10 13.2 V16.6 M5.5 11 L8.4 7.6 L10.6 9.8 L12.2 8.4 L14.5 11",
            "M3.4 14.8 A7.2 7.2 0 1 1 16.6 14.8 M10 12 L13.6 7.6 M10 12 A0.6 0.6 0 1 0 10 12.1",
            "M4 16 L4.8 12.6 L13.4 4 L16 6.6 L7.4 15.2 Z M11.6 5.8 L14.2 8.4"};
    private static final String LOGO = "M16 4 L30 28 H24.4 L16 13.6 L7.6 28 H2 Z";
    private static final String LOGO_BODY = "M16 19.6 L17.2 22.6 L20.2 23.8 L17.2 25 L16 28 L14.8 25 L11.8 23.8 L14.8 22.6 Z";
    private static final int CELL = 64;
    private static final Color ACCENT = Color.web("#A08CF8");

    public static void main(String[] args) {
        File out = new File(args[0]);
        Platform.startup(() -> {
            try {
                draw(out);
                System.exit(0);
            } catch (Exception e) {
                e.printStackTrace();
                System.exit(1);
            }
        });
    }

    private static void draw(File out) throws Exception {
        save(icons(), CELL * 4, CELL * 4, new File(out, "icons.png"));
        save(side(), 212, 540, new File(out, "side.png"));
    }

    private static Group icons() {
        Group all = new Group(new Rectangle(CELL * 4, CELL * 4, Color.TRANSPARENT));
        for (int i = 0; i < ICONS.length; i++) {
            SVGPath path = new SVGPath();
            path.setContent(ICONS[i]);
            path.setFill(Color.TRANSPARENT);
            path.setStroke(Color.WHITE);
            path.setStrokeWidth(1.7);
            path.setStrokeLineCap(StrokeLineCap.ROUND);
            path.setStrokeLineJoin(StrokeLineJoin.ROUND);
            all.getChildren().add(cell(path, i, CELL / 20.0));
        }
        SVGPath letter = new SVGPath();
        letter.setContent(LOGO);
        letter.setFill(Color.WHITE);
        SVGPath body = new SVGPath();
        body.setContent(LOGO_BODY);
        body.setFill(ACCENT);
        all.getChildren().add(cell(new Group(letter, body), ICONS.length, CELL / 32.0));
        return all;
    }

    private static Group cell(Node node, int index, double scale) {
        Group cell = new Group(node);
        cell.getTransforms().addAll(new Translate(index % 4 * CELL, index / 4 * CELL), new Scale(scale, scale));
        return cell;
    }

    /** Lateral del menú: una constelación y un planeta con anillo, muy apagados para que el texto se lea. */
    private static Group side() {
        Rectangle back = new Rectangle(212, 540, new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#17191F")), new Stop(0.55, Color.web("#191A26")), new Stop(1, Color.web("#231F3B"))));
        Group all = new Group(back);
        double[][] stars = {{24, 300}, {62, 332}, {58, 384}, {112, 352}, {150, 306}, {166, 372}};
        int[][] links = {{0, 1}, {1, 2}, {1, 3}, {3, 4}, {3, 5}};
        for (int[] link : links) {
            Line line = new Line(stars[link[0]][0], stars[link[0]][1], stars[link[1]][0], stars[link[1]][1]);
            line.setStroke(ACCENT.deriveColor(0, 1, 1, 0.16));
            all.getChildren().add(line);
        }
        for (double[] star : stars) {
            all.getChildren().add(new Circle(star[0], star[1], 2.2, ACCENT.deriveColor(0, 1, 1, 0.45)));
        }
        java.util.Random random = new java.util.Random(7);
        for (int i = 0; i < 46; i++) {
            all.getChildren().add(new Circle(random.nextDouble() * 212, random.nextDouble() * 540, 0.5 + random.nextDouble() * 0.7,
                    Color.gray(1, 0.10 + random.nextDouble() * 0.22)));
        }
        Circle planet = new Circle(150, 476, 46, new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#5A4CA6")), new Stop(1, Color.web("#241F42"))));
        Ellipse ring = new Ellipse(150, 476, 78, 17);
        ring.setFill(Color.TRANSPARENT);
        ring.setStroke(ACCENT.deriveColor(0, 1, 1, 0.35));
        ring.setStrokeWidth(3);
        ring.setRotate(-18);
        Group world = new Group(planet, ring);
        world.setOpacity(0.55);
        all.getChildren().add(world);
        all.setClip(new Rectangle(212, 540));
        return all;
    }

    private static void save(Group group, int width, int height, File file) throws Exception {
        new Scene(new Group(group), width, height, Color.TRANSPARENT);
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        parameters.setViewport(new javafx.geometry.Rectangle2D(0, 0, width, height));
        WritableImage image = group.snapshot(parameters, new WritableImage(width, height));
        BufferedImage png = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                png.setRGB(x, y, image.getPixelReader().getArgb(x, y));
            }
        }
        ImageIO.write(png, "png", file);
    }
}
