package kaldrun.fabric;

import kaldrun.common.ui.EmoteWheelScreen;
import kaldrun.common.ui.HudEditorScreen;
import kaldrun.common.ui.UiScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

import java.util.function.Predicate;

/** Muestra una {@link UiScreen} en Minecraft. */
final class GameScreen extends VersionScreen {

    private final UiScreen ui;
    private final KaldrunClientMod mod;
    private final Screen previous;

    /** @param previous a donde vuelve al cerrarse, o nulo para volver al juego */
    GameScreen(UiScreen ui, KaldrunClientMod mod, Screen previous) {
        this.ui = ui;
        this.mod = mod;
        this.previous = previous;
    }

    Screen previous() {
        return previous;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(previous);
    }

    /** El editor ya dibuja los elementos en su sitio. */
    boolean hidesHud() {
        return ui instanceof HudEditorScreen;
    }

    @Override
    protected void init() {
        ui.resize(width, height);
    }

    @Override
    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        if (minecraft.level == null) {
            graphics.fill(0, 0, width, height, 0xFF0B0C10); // en el menú principal no hay mundo detrás
        }
        ui.render(new GuiCanvas(graphics, font), mouseX, mouseY);
    }

    @Override
    void clicked(double x, double y, int button) {
        ui.click((int) x, (int) y, button);
    }

    @Override
    void dragged(double x, double y) {
        ui.drag((int) x, (int) y);
    }

    @Override
    void released() {
        ui.release();
    }

    @Override
    void scrolled(double x, double y, double amount) {
        ui.scroll((int) x, (int) y, amount);
    }

    @Override
    boolean pressed(int key) {
        return ui.key(key);
    }

    @Override
    boolean released(Predicate<KeyMapping> key) {
        if (ui instanceof EmoteWheelScreen wheel && key.test(mod.emoteKey)) {
            wheel.confirm();
            return true;
        }
        return false;
    }

    @Override
    void typed(char character) {
        ui.type(character);
    }

    @Override
    public void removed() {
        ui.closed();
    }

    /** En un mundo local el juego tampoco se detiene, igual que en un servidor. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
