package kaldrun.fabric;

import com.mojang.blaze3d.systems.RenderSystem;
import kaldrun.common.hud.HudCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Dibuja en la interfaz de Minecraft. */
final class GuiCanvas implements HudCanvas {

    private static final Style REGULAR = Style.EMPTY.withFont(VersionCompat.id("inter"));
    private static final Style STRONG = Style.EMPTY.withFont(VersionCompat.id("inter_semibold"));

    private static final ResourceLocation ICONS = VersionCompat.id("textures/gui/icons.png");
    private static final ResourceLocation SIDE = VersionCompat.id("textures/gui/side.png");

    final GuiGraphics graphics;
    private final Font font;

    GuiCanvas(GuiGraphics graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    private static Component styled(String text, boolean strong) {
        return Component.literal(text).setStyle(strong ? STRONG : REGULAR);
    }

    @Override
    public void text(String text, int x, int y, int color, boolean shadow) {
        graphics.drawString(font, text, x, y, color, shadow);
    }

    @Override
    public int textWidth(String text) {
        return font.width(text);
    }

    @Override
    public void label(String text, int x, int y, int color, boolean strong) {
        graphics.drawString(font, styled(text, strong), x, y, color, false);
    }

    @Override
    public int labelWidth(String text, boolean strong) {
        return font.width(styled(text, strong));
    }

    @Override
    public void fill(int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + height, color);
    }

    @Override
    public void item(Object stack, int x, int y) {
        graphics.renderItem((ItemStack) stack, x, y);
        graphics.renderItemDecorations(font, (ItemStack) stack, x, y, "");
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

    @Override
    public void clip(int x, int y, int width, int height) {
        graphics.enableScissor(x, y, x + width, y + height);
    }

    @Override
    public void unclip() {
        graphics.disableScissor();
    }
}
