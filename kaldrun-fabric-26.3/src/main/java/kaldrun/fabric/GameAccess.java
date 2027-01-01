package kaldrun.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;

import java.util.List;
import java.util.function.Consumer;

/** Nombres y lugares que cambiaron en Minecraft 26. Estos son los de 26.3. */
final class GameAccess {

    static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;

    private GameAccess() {
    }

    static Screen screen(Minecraft minecraft) {
        return minecraft.gui.screen();
    }

    static void setScreen(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    static boolean isHudHidden(Minecraft minecraft) {
        return minecraft.gui.hud.isHidden();
    }

    static void registerHud(Consumer<GuiCanvas> hud) {
        HudElementRegistry.addLast(VersionCompat.id("hud"),
                (graphics, delta) -> hud.accept(new GuiCanvas(graphics, Minecraft.getInstance().font)));
    }

    static KeyMapping register(KeyMapping key) {
        return KeyMappingHelper.registerKeyMapping(key);
    }

    static List<AbstractWidget> widgets(Screen screen) {
        return Screens.getWidgets(screen);
    }

    /** Vuelve a dibujar el terreno ya cargado. */
    static void rebuildTerrain(Minecraft minecraft) {
        minecraft.levelExtractor.allChanged();
    }

    static void rotate(PoseStack pose, Quaternionf rotation) {
        pose.rotate(rotation);
    }

    static Item whiteWool() {
        return Items.WOOL.white();
    }
}
