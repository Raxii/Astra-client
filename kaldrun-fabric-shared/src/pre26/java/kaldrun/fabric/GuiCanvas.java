package kaldrun.fabric;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

/** Dibuja en la interfaz de Minecraft, hasta 1.21.11. */
final class GuiCanvas extends VersionCanvas {

    private static final Style REGULAR = font("inter");
    private static final Style STRONG = font("inter_semibold");

    private final Font font;

    GuiCanvas(GuiGraphics graphics, Font font) {
        super(graphics);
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
    public void clip(int x, int y, int width, int height) {
        graphics.enableScissor(x, y, x + width, y + height);
    }

    @Override
    public void unclip() {
        graphics.disableScissor();
    }

    int width() {
        return graphics.guiWidth();
    }

    int height() {
        return graphics.guiHeight();
    }
}
