package kaldrun.fabric;

import com.mojang.blaze3d.platform.InputConstants;

/** Minecraft 26.3 numera las teclas y los botones como SDL. Las pantallas comunes usan la numeración anterior, la de GLFW. */
public final class Input {

    private Input() {
    }

    public static int button(int button) {
        return switch (button) {
            case InputConstants.MOUSE_BUTTON_LEFT -> 0;
            case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
            default -> button - 1;
        };
    }

    /** Sólo las teclas que usan las pantallas. El resto devuelve -1. */
    static int key(int key) {
        return switch (key) {
            case InputConstants.KEY_BACKSPACE -> 259;
            case InputConstants.KEY_RETURN -> 257;
            default -> -1;
        };
    }
}
