package kaldrun.common.hud;

/**
 * Posición relativa al borde o centro más cercano, para que los elementos sigan en su sitio al cambiar el tamaño
 * de la ventana o la escala de la interfaz.
 *
 * @param horizontal 0 izquierda, 1 centro, 2 derecha
 * @param vertical   0 arriba, 1 centro, 2 abajo
 * @param dx         distancia al ancla hacia la derecha
 * @param dy         distancia al ancla hacia abajo
 */
public record HudPosition(int horizontal, int vertical, int dx, int dy) {

    private static final int LIMIT = 10_000;

    public HudPosition {
        if (horizontal < 0 || horizontal > 2 || vertical < 0 || vertical > 2
                || Math.abs(dx) > LIMIT || Math.abs(dy) > LIMIT) {
            throw new IllegalArgumentException("Posición de HUD no válida");
        }
    }

    /** Elige el ancla según el tercio de la pantalla en el que queda el centro del elemento. */
    public static HudPosition at(int x, int y, int width, int height, int screenWidth, int screenHeight) {
        int h = third(x + width / 2, screenWidth);
        int v = third(y + height / 2, screenHeight);
        return new HudPosition(h, v, x - origin(h, width, screenWidth), y - origin(v, height, screenHeight));
    }

    /** Siempre dentro de la pantalla. */
    public int x(int width, int screenWidth) {
        return clamp(origin(horizontal, width, screenWidth) + dx, screenWidth - width);
    }

    public int y(int height, int screenHeight) {
        return clamp(origin(vertical, height, screenHeight) + dy, screenHeight - height);
    }

    private static int third(int center, int length) {
        return center < length / 3 ? 0 : center > length - length / 3 ? 2 : 1;
    }

    private static int origin(int anchor, int size, int length) {
        return (length - size) * anchor / 2;
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(value, Math.max(0, max)));
    }
}
