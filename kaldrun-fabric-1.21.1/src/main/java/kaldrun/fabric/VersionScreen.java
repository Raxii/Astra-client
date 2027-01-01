package kaldrun.fabric;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Diferencias de {@link Screen} en Minecraft 1.21.1. */
abstract class VersionScreen extends Screen {

    VersionScreen() {
        super(Component.literal("ASTRAL"));
    }

    abstract boolean scrolled(double x, double y, double amount);

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return scrolled(x, y, vertical);
    }
}
