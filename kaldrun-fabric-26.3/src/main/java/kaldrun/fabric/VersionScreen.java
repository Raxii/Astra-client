package kaldrun.fabric;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.Predicate;

/** Dibujo, ratón y teclado de {@link Screen} en Minecraft 26.3. */
abstract class VersionScreen extends Screen {

    VersionScreen() {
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

    /** Minecraft lo dibuja antes que la pantalla y desenfocaría el mundo. */
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        draw(new GuiCanvas(graphics, font), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        clicked(event.x(), event.y(), Input.button(event.button()));
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        dragged(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        released();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scrolled(x, y, vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return pressed(Input.key(event.key())) || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return released(mapping -> mapping.matches(event)) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        for (char character : Character.toChars(event.codepoint())) {
            typed(character);
        }
        return true;
    }
}
