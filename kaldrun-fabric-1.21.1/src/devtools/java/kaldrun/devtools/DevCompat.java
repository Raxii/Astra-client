package kaldrun.devtools;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;

import java.util.function.Function;

/** Diferencias entre versiones para las herramientas de desarrollo. */
final class DevCompat {

    private DevCompat() {
    }

    static void create(Minecraft minecraft, String name, LevelSettings settings, WorldOptions options,
                       Function<RegistryAccess, WorldDimensions> dimensions) {
        minecraft.createWorldOpenFlows().createFreshLevel(name, settings, options, dimensions, minecraft.screen);
    }

    static void open(Minecraft minecraft, String name) {
        minecraft.createWorldOpenFlows().openWorld(name, () -> { });
    }

    static void leave(Minecraft minecraft, Screen next) {
        minecraft.disconnect(next);
    }
}
