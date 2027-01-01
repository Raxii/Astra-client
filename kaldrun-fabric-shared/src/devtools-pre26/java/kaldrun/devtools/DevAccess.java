package kaldrun.devtools;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Pantallas, ratón y teclado hasta Minecraft 1.21.11. Las pulsaciones siguen el mismo camino que las reales. */
final class DevAccess {

    private DevAccess() {
    }

    static boolean loading(Minecraft minecraft) {
        return minecraft.getOverlay() != null || minecraft.screen == null;
    }

    static Screen screen(Minecraft minecraft) {
        return minecraft.screen;
    }

    static void setScreen(Minecraft minecraft, Screen screen) {
        minecraft.setScreen(screen);
    }

    static void hideHud(Minecraft minecraft) {
        minecraft.options.hideGui = true;
    }

    static void eachFrame(Runnable action) {
        HudRenderCallback.EVENT.register((graphics, ignored) -> action.run());
    }

    static void mouse(Minecraft minecraft, boolean left) {
        long window = DevCompat.window(minecraft);
        int button = left ? GLFW.GLFW_MOUSE_BUTTON_LEFT : GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        var callback = GLFW.glfwSetMouseButtonCallback(window, null);
        GLFW.glfwSetMouseButtonCallback(window, callback);
        callback.invoke(window, button, GLFW.GLFW_PRESS, 0);
        callback.invoke(window, button, GLFW.GLFW_RELEASE, 0);
    }

    static void cursor(Minecraft minecraft, double x, double y) {
        long window = DevCompat.window(minecraft);
        var callback = GLFW.glfwSetCursorPosCallback(window, null);
        GLFW.glfwSetCursorPosCallback(window, callback);
        callback.invoke(window, x, y);
        callback.invoke(window, x, y); // el juego ignora el primer movimiento tras abrir una pantalla
    }

    static void key(Minecraft minecraft, String name, boolean down) {
        long window = DevCompat.window(minecraft);
        int key = InputConstants.getKey("key.keyboard." + name).getValue();
        var callback = GLFW.glfwSetKeyCallback(window, null);
        GLFW.glfwSetKeyCallback(window, callback);
        callback.invoke(window, key, GLFW.glfwGetKeyScancode(key), down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
    }
}
