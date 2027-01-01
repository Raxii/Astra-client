package kaldrun.devtools;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.resources.Identifier;

/** Pantallas, ratón y teclado en Minecraft 26.3. Las pulsaciones siguen el mismo camino que las reales. */
final class DevAccess {

    private DevAccess() {
    }

    static boolean loading(Minecraft minecraft) {
        return minecraft.gui.overlay() != null || minecraft.gui.screen() == null;
    }

    static Screen screen(Minecraft minecraft) {
        return minecraft.gui.screen();
    }

    static void setScreen(Minecraft minecraft, Screen screen) {
        minecraft.gui.setScreen(screen);
    }

    static void hideHud(Minecraft minecraft) {
        if (!minecraft.gui.hud.isHidden()) {
            minecraft.gui.hud.toggle();
        }
    }

    static void eachFrame(Runnable action) {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("kaldrun-devtools", "frame"), (graphics, delta) -> action.run());
    }

    static void mouse(Minecraft minecraft, boolean left) {
        long window = minecraft.getWindow().handle();
        var button = new MouseButtonInfo(left ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT, 0);
        minecraft.mouseHandler.onButton(window, button, InputConstants.PRESS);
        minecraft.mouseHandler.onButton(window, button, InputConstants.RELEASE);
    }

    static void cursor(Minecraft minecraft, double x, double y) {
        long window = minecraft.getWindow().handle();
        minecraft.mouseHandler.onMove(window, x, y, 0, 0);
        minecraft.mouseHandler.onMove(window, x, y, 0, 0); // el juego ignora el primer movimiento tras abrir una pantalla
    }

    static void key(Minecraft minecraft, String name, boolean down) {
        int key = InputConstants.getKey("key.keyboard." + name).getValue();
        int code = name.equals("escape") ? 27 : name.charAt(0);
        minecraft.keyboardHandler.keyPress(minecraft.getWindow().handle(), down ? InputConstants.PRESS : InputConstants.RELEASE,
                new KeyEvent(key, code, 0));
    }
}
