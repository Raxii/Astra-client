package kaldrun.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;

import java.util.List;
import java.util.function.Consumer;

/** Nombres y lugares que cambiaron en Minecraft 26. Estos valen hasta 1.21.11. */
final class GameAccess {

    static final int FULL_BRIGHT = LightTexture.FULL_BRIGHT;

    private GameAccess() {
    }

    static Screen screen(Minecraft minecraft) {
        return minecraft.screen;
    }

    static void setScreen(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }

    static boolean isHudHidden(Minecraft minecraft) {
        return minecraft.options.hideGui;
    }

    static void registerHud(Consumer<GuiCanvas> hud) {
        // El segundo parámetro cambia de tipo entre versiones y no hace falta.
        HudRenderCallback.EVENT.register((graphics, ignored) -> hud.accept(new GuiCanvas(graphics, Minecraft.getInstance().font)));
    }

    static KeyMapping register(KeyMapping key) {
        return KeyBindingHelper.registerKeyBinding(key);
    }

    static List<AbstractWidget> widgets(Screen screen) {
        return Screens.getButtons(screen);
    }

    /** Vuelve a dibujar el terreno ya cargado. */
    static void rebuildTerrain(Minecraft minecraft) {
        minecraft.levelRenderer.allChanged();
    }

    static void rotate(PoseStack pose, Quaternionf rotation) {
        pose.mulPose(rotation);
    }

    static Item whiteWool() {
        return Items.WHITE_WOOL;
    }
}
