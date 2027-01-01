package kaldrun.fabric;

import kaldrun.common.hud.HudCanvas;
import kaldrun.common.ui.MenuScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/** Acceso al menú de ASTRAL desde el menú principal y el de pausa. */
final class MenuButton extends AbstractButton {

    private static final int MARGIN = 6;
    private static final int WIDTH = 76;

    private final KaldrunClientMod mod;

    private MenuButton(KaldrunClientMod mod, int x) {
        super(x, MARGIN, WIDTH, 20, Component.literal("ASTRAL"));
        this.mod = mod;
    }

    static void register(KaldrunClientMod mod) {
        ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
            if (screen instanceof TitleScreen || screen instanceof PauseScreen) {
                Screens.getButtons(screen).add(new MenuButton(mod, width - WIDTH - MARGIN));
            }
        });
    }

    @Override
    public void onPress() {
        mod.host.open(new MenuScreen(mod.client, mod.host, MenuScreen.Tab.MODULES));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GuiCanvas canvas = new GuiCanvas(graphics, Minecraft.getInstance().font);
        boolean active = isHoveredOrFocused();
        canvas.fill(getX(), getY(), width, height, active ? 0xFFA08CF8 : 0xFF3A3D49);
        canvas.fill(getX() + 1, getY() + 1, width - 2, height - 2, active ? 0xFF28243F : 0xF0101115);
        canvas.icon(HudCanvas.Icon.LOGO, getX() + 6, getY() + 4, 12, 0xFFFFFFFF);
        canvas.label("ASTRAL", getX() + 24, getY() + 7, 0xFFF5F5F7, true);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
