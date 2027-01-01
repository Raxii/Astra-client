package kaldrun.fabric;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Predicate;

/** Dibujo, ratón y teclado de {@link Screen} hasta Minecraft 1.21.1, salvo la rueda del ratón. */
abstract class InputScreen extends Screen {

    InputScreen() {
        super(Component.literal("AZKERON"));
    }

    abstract void draw(GuiCanvas canvas, int mouseX, int mouseY);

    abstract void clicked(double x, double y, int button);

    abstract void dragged(double x, double y);

    abstract void released();

    abstract void scrolled(double x, double y, double amount);

    /** @return cierto si la pantalla usó la tecla */
    abstract boolean pressed(int key);

    /** @param key indica si la tecla soltada es la de una asignación */
    abstract boolean released(Predicate<KeyMapping> key);

    abstract void typed(char character);

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Por encima de los objetos que dibuja el HUD.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        draw(new GuiCanvas(graphics, font), mouseX, mouseY);
        graphics.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        clicked(x, y, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        dragged(x, y);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        released();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        return pressed(key) || super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        return released(mapping -> mapping.matches(key, scanCode)) || super.keyReleased(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        typed(character);
        return true;
    }
}
