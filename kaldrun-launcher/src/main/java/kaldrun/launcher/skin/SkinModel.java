package kaldrun.launcher.skin;

import java.util.ArrayList;
import java.util.List;

/** Cajas del personaje y el lugar de la textura que usa cada cara. Las unidades son píxeles de la skin. */
public final class SkinModel {

    public enum Part {
        HEAD("Cabeza"), BODY("Cuerpo"), RIGHT_ARM("Brazo derecho"), LEFT_ARM("Brazo izquierdo"), RIGHT_LEG("Pierna derecha"),
        LEFT_LEG("Pierna izquierda");

        public final String title;

        Part(String title) {
            this.title = title;
        }
    }

    public enum Side {
        TOP("arriba"), BOTTOM("abajo"), RIGHT("lado derecho"), FRONT("frente"), LEFT("lado izquierdo"), BACK("espalda");

        public final String title;

        Side(String title) {
            this.title = title;
        }
    }

    /** Rectángulo de la textura. */
    public record Face(Side side, int x, int y, int width, int height) {
        public boolean contains(int px, int py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    /**
     * @param outer capa exterior: pelo, chaqueta y demás, que admite transparencia
     * @param u     esquina de su desarrollo en la textura
     * @param x     esquina en el espacio; el suelo está en y = 24 y el personaje mira hacia z negativa
     * @param grow  cuánto sobresale
     */
    public record Box(Part part, boolean outer, int u, int v, int width, int height, int depth, double x, double y, double z,
                      double grow) {

        public List<Face> faces() {
            return List.of(new Face(Side.TOP, u + depth, v, width, depth), new Face(Side.BOTTOM, u + depth + width, v, width, depth),
                    new Face(Side.RIGHT, u, v + depth, depth, height), new Face(Side.FRONT, u + depth, v + depth, width, height),
                    new Face(Side.LEFT, u + depth + width, v + depth, depth, height),
                    new Face(Side.BACK, u + 2 * depth + width, v + depth, width, height));
        }
    }

    private SkinModel() {
    }

    /** Primero las interiores, para que la capa exterior se dibuje encima. */
    public static List<Box> boxes(boolean slim) {
        int arm = slim ? 3 : 4;
        List<Box> boxes = new ArrayList<>();
        for (boolean outer : new boolean[] {false, true}) {
            double grow = outer ? 0.25 : 0;
            boxes.add(new Box(Part.HEAD, outer, outer ? 32 : 0, 0, 8, 8, 8, -4, -8, -4, outer ? 0.5 : 0));
            boxes.add(new Box(Part.BODY, outer, 16, outer ? 32 : 16, 8, 12, 4, -4, 0, -2, grow));
            boxes.add(new Box(Part.RIGHT_ARM, outer, 40, outer ? 32 : 16, arm, 12, 4, -4 - arm, 0, -2, grow));
            boxes.add(new Box(Part.LEFT_ARM, outer, outer ? 48 : 32, 48, arm, 12, 4, 4, 0, -2, grow));
            boxes.add(new Box(Part.RIGHT_LEG, outer, 0, outer ? 32 : 16, 4, 12, 4, -4, 12, -2, grow));
            boxes.add(new Box(Part.LEFT_LEG, outer, outer ? 0 : 16, 48, 4, 12, 4, 0, 12, -2, grow));
        }
        return boxes;
    }
}
