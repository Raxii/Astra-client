package kaldrun.devtools;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Map;

/** Diferencias entre versiones para las herramientas de desarrollo. */
final class DevCompat {

    private static final Map<String, String> RULES = Map.of("doDaylightCycle", "advance_time",
            "doWeatherCycle", "advance_weather", "doMobSpawning", "spawn_mobs",
            "doTraderSpawning", "spawn_wandering_traders", "randomTickSpeed", "random_tick_speed",
            "sendCommandFeedback", "send_command_feedback", "announceAdvancements", "show_advancement_messages");

    private DevCompat() {
    }

    static void create(Minecraft minecraft, String name, boolean flat, WorldOptions options) {
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.NORMAL, true,
                new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(name, settings, options, registries -> flat
                ? WorldPresets.createFlatWorldDimensions(registries)
                : WorldPresets.createNormalWorldDimensions(registries), minecraft.screen);
    }

    static long window(Minecraft minecraft) {
        return minecraft.getWindow().handle();
    }

    static void open(Minecraft minecraft, String name) {
        minecraft.createWorldOpenFlows().openWorld(name, () -> { });
    }

    static void leave(Minecraft minecraft, Screen next) {
        if (minecraft.level != null) {
            minecraft.level.disconnect(Component.empty());
        }
        minecraft.disconnect(next, false);
    }

    /** Las reglas del juego cambiaron de nombre en 1.21.11. */
    static String command(String command) {
        String[] words = command.split(" ", 3);
        return words[0].equals("gamerule") ? "gamerule " + RULES.get(words[1]) + " " + words[2] : command;
    }

    /** La imagen llega unos cuadros después, pero con el contenido de este. */
    static void screenshot(Minecraft minecraft, Path file) {
        Screenshot.takeScreenshot(minecraft.getMainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(file);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
