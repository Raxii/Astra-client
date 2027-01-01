package kaldrun.common.hud;

/** Operaciones de dibujo que aporta cada versión de Minecraft. Coordenadas de interfaz y colores ARGB. */
public interface HudCanvas {

    int LINE = 9;

    /** En el orden de textures/gui/icons.png. */
    enum Icon { MODULES, PRESETS, COSMETICS, EMOTES, GRAPHICS, PERFORMANCE, EDIT, LOGO }

    /** Letra de Minecraft. */
    void text(String text, int x, int y, int color, boolean shadow);

    int textWidth(String text);

    /** Letra de AZKERON, para los menús. */
    void label(String text, int x, int y, int color, boolean strong);

    int labelWidth(String text, boolean strong);

    void fill(int x, int y, int width, int height, int color);

    /** @param stack el objeto que entregó {@link GameView} */
    void item(Object stack, int x, int y);

    /** Icono de 18 x 18. @param effect el objeto que entregó {@link GameView} */
    void effect(Object effect, int x, int y);

    /** @param color tinte; blanco conserva los colores originales */
    void icon(Icon icon, int x, int y, int size, int color);

    /** Ilustración del lateral de los menús, recortada a esa altura. */
    void side(int x, int y, int width, int height);

    void push();

    void translate(float x, float y);

    void scale(float factor);

    void pop();

    /** Recorta lo que se dibuje hasta {@link #unclip()}. Ignora {@link #translate} y {@link #scale}. */
    void clip(int x, int y, int width, int height);

    void unclip();
}
