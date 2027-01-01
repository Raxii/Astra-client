package kaldrun.devtools;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.IOException;
import java.nio.file.Path;

/** Diferencias entre versiones para las herramientas de desarrollo. */
final class DevCompat {

    private DevCompat() {
    }

    static void create(Minecraft minecraft, String name, boolean flat, WorldOptions options) {
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.NORMAL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(name, settings, options, registries -> flat
                ? registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getOrThrow(WorldPresets.FLAT).createWorldDimensions()
                : WorldPresets.createNormalWorldDimensions(registries), minecraft.screen);
    }

    static long window(Minecraft minecraft) {
        return minecraft.getWindow().getWindow();
    }

    static void open(Minecraft minecraft, String name) {
        minecraft.createWorldOpenFlows().openWorld(name, () -> { });
    }

    static void leave(Minecraft minecraft, Screen next) {
        if (minecraft.level != null) {
            minecraft.level.disconnect();
        }
        minecraft.disconnect(next);
    }

    static String command(String command) {
        return command;
    }

    static void screenshot(Minecraft minecraft, Path file) throws IOException {
        try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            image.writeToFile(file);
        }
    }
}
