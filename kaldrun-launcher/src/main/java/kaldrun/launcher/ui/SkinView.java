package kaldrun.launcher.ui;

import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;
import kaldrun.launcher.skin.SkinImage;
import kaldrun.launcher.skin.SkinModel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Personaje en 3D que se gira arrastrando y se acerca con la rueda. También se puede pintar sobre él. */
final class SkinView extends Region {

    /** JavaFX suaviza las texturas: cada píxel se amplía para conservar los bordes nítidos. */
    private static final int SCALE = 16;
    private static final int TEXTURE = SkinImage.SIZE * SCALE;

    private final Group model = new Group();
    private final List<MeshView> outer = new ArrayList<>();
    private final WritableImage texture = new WritableImage(TEXTURE, TEXTURE);
    private final PhongMaterial material = new PhongMaterial(Color.WHITE, texture, null, null, null);
    private final Rotate yaw = new Rotate(-28, Rotate.Y_AXIS);
    private final Rotate pitch = new Rotate(-10, Rotate.X_AXIS);
    private final Translate distance = new Translate(0, 0, -72);
    private final SubScene scene;
    private double lastX;
    private double lastY;
    private boolean painting;
    private BiConsumer<Integer, Integer> paint;
    private Runnable strokeStart = () -> { };
    private Runnable strokeEnd = () -> { };

    SkinView() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setFieldOfView(32);
        camera.setNearClip(1);
        camera.setFarClip(400);
        camera.getTransforms().add(distance);
        PointLight light = new PointLight(Color.gray(0.38));
        light.getTransforms().add(new Translate(-30, -50, -80));
        model.getTransforms().addAll(pitch, yaw, new Translate(0, -8, 0)); // gira alrededor de la cintura
        Group root = new Group(model, new AmbientLight(Color.gray(0.74)), light);
        scene = new SubScene(root, 10, 10, true, SceneAntialiasing.BALANCED);
        scene.setCamera(camera);
        getChildren().add(scene);
        setMinSize(200, 260);
        setAccessibleText("Vista 3D de la skin");

        setOnMousePressed(e -> {
            lastX = e.getX();
            lastY = e.getY();
            painting = paint != null && e.getButton() == MouseButton.PRIMARY && e.getPickResult().getIntersectedNode() instanceof MeshView;
            if (painting) {
                strokeStart.run();
                paintAt(e);
            }
        });
        setOnMouseDragged(e -> {
            if (painting) {
                paintAt(e);
                return;
            }
            yaw.setAngle(yaw.getAngle() - (e.getX() - lastX) * 0.6);
            pitch.setAngle(Math.clamp(pitch.getAngle() + (e.getY() - lastY) * 0.4, -80, 80));
            lastX = e.getX();
            lastY = e.getY();
        });
        setOnMouseReleased(e -> {
            if (painting) {
                painting = false;
                strokeEnd.run();
            }
        });
        setOnScroll(e -> {
            distance.setZ(Math.clamp(distance.getZ() + e.getDeltaY() * 0.12, -120, -28));
            e.consume(); // si no, también se desplaza la página
        });
    }

    /** @param paint recibe el píxel de la textura, o nulo si sólo se puede mirar */
    void onPaint(Runnable start, BiConsumer<Integer, Integer> paint, Runnable end) {
        strokeStart = start;
        this.paint = paint;
        strokeEnd = end;
    }

    private void paintAt(MouseEvent event) {
        PickResult pick = event.getPickResult();
        if (pick.getIntersectedNode() instanceof MeshView && pick.getIntersectedTexCoord() != null) {
            paint.accept(Math.clamp((int) (pick.getIntersectedTexCoord().getX() * SkinImage.SIZE), 0, SkinImage.SIZE - 1),
                    Math.clamp((int) (pick.getIntersectedTexCoord().getY() * SkinImage.SIZE), 0, SkinImage.SIZE - 1));
        }
    }

    void turn(double degrees) {
        yaw.setAngle(yaw.getAngle() + degrees);
    }

    void setModel(boolean slim) {
        boolean visible = outer.isEmpty() || outer.getFirst().isVisible();
        model.getChildren().clear();
        outer.clear();
        for (SkinModel.Box box : SkinModel.boxes(slim)) {
            MeshView view = new MeshView(mesh(box));
            view.setMaterial(material);
            view.setCullFace(CullFace.NONE);
            if (box.outer()) {
                view.setVisible(visible);
                outer.add(view);
            }
            model.getChildren().add(view);
        }
    }

    void showOuterLayer(boolean show) {
        outer.forEach(v -> v.setVisible(show));
    }

    void setImage(SkinImage image) {
        int[] row = new int[TEXTURE];
        for (int y = 0; y < SkinImage.SIZE; y++) {
            for (int x = 0; x < TEXTURE; x++) {
                row[x] = image.get(x / SCALE, y);
            }
            for (int line = 0; line < SCALE; line++) {
                texture.getPixelWriter().setPixels(0, y * SCALE + line, TEXTURE, 1, PixelFormat.getIntArgbInstance(), row, 0, TEXTURE);
            }
        }
        material.setDiffuseMap(null); // JavaFX no detecta los cambios de una textura ya cargada
        material.setDiffuseMap(texture);
    }

    /** Cada cara tiene sus cuatro puntos, en el orden arriba izquierda, arriba derecha, abajo derecha y abajo izquierda de la textura. */
    private static TriangleMesh mesh(SkinModel.Box b) {
        float x0 = (float) (b.x() - b.grow());
        float x1 = (float) (b.x() + b.width() + b.grow());
        float y0 = (float) (b.y() - b.grow());
        float y1 = (float) (b.y() + b.height() + b.grow());
        float z0 = (float) (b.z() - b.grow());
        float z1 = (float) (b.z() + b.depth() + b.grow());
        TriangleMesh mesh = new TriangleMesh();
        for (SkinModel.Face face : b.faces()) {
            float[] points = switch (face.side()) {
                case TOP -> new float[] {x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0};
                case BOTTOM -> new float[] {x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0};
                case RIGHT -> new float[] {x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1};
                case FRONT -> new float[] {x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0};
                case LEFT -> new float[] {x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0};
                case BACK -> new float[] {x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1};
            };
            int p = mesh.getPoints().size() / 3;
            mesh.getPoints().addAll(points);
            float margin = 0.02f; // evita que asome el color de la cara vecina
            float u0 = (face.x() + margin) / SkinImage.SIZE;
            float u1 = (face.x() + face.width() - margin) / SkinImage.SIZE;
            float v0 = (face.y() + margin) / SkinImage.SIZE;
            float v1 = (face.y() + face.height() - margin) / SkinImage.SIZE;
            mesh.getTexCoords().addAll(u0, v0, u1, v0, u1, v1, u0, v1);
            mesh.getFaces().addAll(p, p, p + 2, p + 2, p + 1, p + 1, p, p, p + 3, p + 3, p + 2, p + 2);
        }
        return mesh;
    }

    /** Frente y espalda en plano, de 36 × 32 píxeles de la skin. Se amplía aquí porque JavaFX los difuminaría. */
    static WritableImage flat(SkinImage image, boolean slim, int scale) {
        WritableImage out = new WritableImage(36 * scale, 32 * scale);
        for (SkinModel.Box box : SkinModel.boxes(slim)) {
            for (SkinModel.Face face : box.faces()) {
                boolean front = face.side() == SkinModel.Side.FRONT;
                if (!front && face.side() != SkinModel.Side.BACK) {
                    continue;
                }
                int left = front ? 8 + (int) box.x() : 28 - (int) box.x() - box.width();
                for (int y = 0; y < face.height(); y++) {
                    for (int x = 0; x < face.width(); x++) {
                        int argb = image.get(face.x() + x, face.y() + y);
                        if (argb >>> 24 > 127) {
                            for (int i = 0; i < scale * scale; i++) {
                                out.getPixelWriter().setArgb((left + x) * scale + i % scale,
                                        (8 + (int) box.y() + y) * scale + i / scale, argb | 0xFF000000);
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    @Override
    protected void layoutChildren() {
        scene.setWidth(getWidth());
        scene.setHeight(getHeight());
    }

    @Override
    protected double computePrefWidth(double height) {
        return 280;
    }

    @Override
    protected double computePrefHeight(double width) {
        return 420;
    }
}
