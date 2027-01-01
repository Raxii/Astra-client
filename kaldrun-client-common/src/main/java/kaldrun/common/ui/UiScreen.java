package kaldrun.common.ui;

import kaldrun.common.hud.HudCanvas;

/** Pantalla dibujada con {@link HudCanvas}. Cada versión de Minecraft la muestra con un adaptador mínimo. */
public abstract class UiScreen {

    protected int width;
    protected int height;

    public void resize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public abstract void render(HudCanvas canvas, int mouseX, int mouseY);

    public void click(int x, int y, int button) {
    }

    public void drag(int x, int y) {
    }

    public void release() {
    }

    public void scroll(int x, int y, double amount) {
    }

    /** @return cierto si la tecla ya tuvo efecto. {@code key} es un código GLFW */
    public boolean key(int key) {
        return false;
    }

    public void type(char character) {
    }

    /** Antes de cerrarse por cualquier motivo. */
    public void closed() {
    }
}
