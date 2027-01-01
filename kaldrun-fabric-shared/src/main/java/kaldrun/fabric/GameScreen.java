package kaldrun.fabric;

import kaldrun.common.ui.EmoteWheelScreen;
import kaldrun.common.ui.HudEditorScreen;
import kaldrun.common.ui.UiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) {
            graphics.fill(0, 0, width, height, 0xFF0B0C10); // en el menú principal no hay mundo detrás
        }
        // Por encima de los objetos que dibuja el HUD.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        ui.render(new GuiCanvas(graphics, font), mouseX, mouseY);
        graphics.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        ui.click((int) x, (int) y, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        ui.drag((int) x, (int) y);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        ui.release();
        return true;
    }

    @Override
    boolean scrolled(double x, double y, double amount) {
        ui.scroll((int) x, (int) y, amount);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        return ui.key(key) || super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        if (ui instanceof EmoteWheelScreen wheel && mod.emoteKey.matches(key, scanCode)) {
            wheel.confirm();
            return true;
        }
        return super.keyReleased(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        ui.type(character);
        return true;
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
