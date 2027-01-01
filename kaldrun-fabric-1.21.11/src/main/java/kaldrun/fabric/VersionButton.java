package kaldrun.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** Botón en Minecraft 1.21.11. */
abstract class VersionButton extends AbstractButton {

    VersionButton(int x, int y, int width, int height) {
        super(x, y, width, height, Component.literal("AZKERON"));
    }

    abstract void press();

    abstract void draw(GuiCanvas canvas);

    @Override
    public void onPress(InputWithModifiers input) {
        press();
    }

    @Override
    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        draw(new GuiCanvas(graphics, Minecraft.getInstance().font));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
