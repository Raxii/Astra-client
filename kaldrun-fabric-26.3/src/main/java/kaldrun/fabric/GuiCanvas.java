package kaldrun.fabric;

import kaldrun.common.hud.HudCanvas;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;

/** Dibuja en la interfaz de Minecraft, en 26.3. */
final class GuiCanvas implements HudCanvas {

    private static final Identifier ICONS = VersionCompat.id("textures/gui/icons.png");
    private static final Identifier SIDE = VersionCompat.id("textures/gui/side.png");

    private static final Style REGULAR = font("inter");
    private static final Style STRONG = font("inter_semibold");

    final GuiGraphicsExtractor graphics;
    private final Font font;

    GuiCanvas(GuiGraphicsExtractor graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    private static Style font(String name) {
        return Style.EMPTY.withFont(new FontDescription.Resource(VersionCompat.id(name)));
    }

    private static Component styled(String text, boolean strong) {
        return Component.literal(text).setStyle(strong ? STRONG : REGULAR);
    }

    @Override
    public void text(String text, int x, int y, int color, boolean shadow) {
        graphics.text(font, text, x, y, color, shadow);
    }

    @Override
    public int textWidth(String text) {
        return font.width(text);
    }

    @Override
    public void label(String text, int x, int y, int color, boolean strong) {
        graphics.text(font, styled(text, strong), x, y, color, false);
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
        graphics.item((ItemStack) stack, x, y);
        graphics.itemDecorations(font, (ItemStack) stack, x, y, "");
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

    @Override
    @SuppressWarnings("unchecked")
    public void effect(Object effect, int x, int y) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite((Holder<MobEffect>) effect), x, y, 18, 18);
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
