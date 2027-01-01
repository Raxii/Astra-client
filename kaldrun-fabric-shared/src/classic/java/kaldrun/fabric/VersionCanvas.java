package kaldrun.fabric;

import com.mojang.blaze3d.systems.RenderSystem;
import kaldrun.common.hud.HudCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/** Dibujo de imágenes y transformaciones hasta Minecraft 1.21.1. */
abstract class VersionCanvas implements HudCanvas {

    private static final ResourceLocation ICONS = VersionCompat.id("textures/gui/icons.png");
    private static final ResourceLocation SIDE = VersionCompat.id("textures/gui/side.png");

    final GuiGraphics graphics;

    VersionCanvas(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    static Style font(String name) {
        return Style.EMPTY.withFont(VersionCompat.id(name));
    }

    @Override
    public void effect(Object effect, int x, int y) {
        graphics.blit(x, y, 0, 18, 18, VersionCompat.effectSprite(Minecraft.getInstance(), effect));
    }

    @Override
    public void icon(Icon icon, int x, int y, int size, int color) {
        RenderSystem.enableBlend();
        graphics.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        graphics.blit(ICONS, x, y, size, size, icon.ordinal() % 4 * 64, icon.ordinal() / 4 * 64, 64, 64, 256, 256);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    @Override
    public void side(int x, int y, int width, int height) {
        // Se ancla abajo, donde está el planeta.
        graphics.blit(SIDE, x, y, width, height, 0, 540 - height * 2, width * 2, height * 2, 212, 540);
    }

    @Override
    public void push() {
        graphics.pose().pushPose();
    }

    @Override
    public void translate(float x, float y) {
        graphics.pose().translate(x, y, 0);
    }

    @Override
    public void scale(float factor) {
        graphics.pose().scale(factor, factor, 1);
    }

    @Override
    public void pop() {
        graphics.pose().popPose();
    }
}
