package kaldrun.fabric;

import kaldrun.common.hud.HudCanvas;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;

/** Dibujo de imágenes y transformaciones en Minecraft 1.21.11. */
abstract class VersionCanvas implements HudCanvas {

    private static final Identifier ICONS = VersionCompat.id("textures/gui/icons.png");
    private static final Identifier SIDE = VersionCompat.id("textures/gui/side.png");

    final GuiGraphics graphics;

    VersionCanvas(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    static Style font(String name) {
        return Style.EMPTY.withFont(new FontDescription.Resource(VersionCompat.id(name)));
    }

    @Override
    @SuppressWarnings("unchecked")
    public void effect(Object effect, int x, int y) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite((Holder<MobEffect>) effect), x, y, 18, 18);
    }

    @Override
    public void icon(Icon icon, int x, int y, int size, int color) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, icon.ordinal() % 4 * 64, icon.ordinal() / 4 * 64, size, size,
                64, 64, 256, 256, color);
    }

    @Override
    public void side(int x, int y, int width, int height) {
        // Se ancla abajo, donde está el planeta.
        graphics.blit(RenderPipelines.GUI_TEXTURED, SIDE, x, y, 0, 540 - height * 2, width, height, width * 2, height * 2,
                212, 540);
    }

    @Override
    public void push() {
        graphics.pose().pushMatrix();
    }

    @Override
    public void translate(float x, float y) {
        graphics.pose().translate(x, y);
    }

    @Override
    public void scale(float factor) {
        graphics.pose().scale(factor, factor);
    }

    @Override
    public void pop() {
        graphics.pose().popMatrix();
    }
}
