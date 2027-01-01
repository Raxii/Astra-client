package kaldrun.launcher.performance;

import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.performance.Graphics.Preset;
import kaldrun.launcher.profile.GameOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphicsTest {

    @TempDir
    Path folder;

    @ParameterizedTest
    @CsvSource({"1.8.9,2015-12-09", "1.12.2,2017-09-18", "1.16.5,2021-01-14", "1.19.2,2022-08-05", "1.20.1,2023-06-12",
            "1.21.1,2024-08-08", "1.21.11,2025-12-09", "26.3,2026-09-15"})
    void everyPresetIsReadBackInEveryFormat(String id, String released) throws IOException {
        GameVersion version = new GameVersion(id, released, true);
        for (Preset preset : Preset.values()) {
            for (Hardware.Tier tier : Hardware.Tier.values()) {
                GameOptions options = new GameOptions(folder);
                Graphics wanted = preset.graphics(tier);
                wanted.write(options, version);
                options.save();
                assertEquals(wanted, adapted(Graphics.read(new GameOptions(folder), version), wanted, released));
                Files.delete(folder.resolve("options.txt"));
            }
        }
    }

    /** Las opciones que esa versión no tiene no se pueden leer. */
    private static Graphics adapted(Graphics read, Graphics wanted, String released) {
        return new Graphics(read.renderDistance(), released.compareTo("2021-11-30") < 0 ? wanted.simulationDistance() : read.simulationDistance(),
                released.compareTo("2020-06-23") < 0 ? wanted.entityDistance() : read.entityDistance(), read.maxFps(), read.vsync(),
                read.fancy(), read.clouds(), read.particles(), read.smoothLighting(), read.entityShadows(),
                released.compareTo("2018-07-18") < 0 ? wanted.biomeBlend() : read.biomeBlend());
    }

    @Test
    void unknownOptionsSurvive() throws IOException {
        Files.writeString(folder.resolve("options.txt"), "version:3955\nkey_key.jump:key.keyboard.space\nresourcePacks:[\"vanilla\",\"file/a.zip\"]\nrenderDistance:12\n");
        GameOptions options = new GameOptions(folder);
        options.set("renderDistance", "6");
        options.save();
        assertEquals(List.of("version:3955", "key_key.jump:key.keyboard.space", "resourcePacks:[\"vanilla\",\"file/a.zip\"]", "renderDistance:6"),
                Files.readAllLines(folder.resolve("options.txt")));
        assertEquals(List.of("vanilla", "file/a.zip"), options.list("resourcePacks"));
    }

    @Test
    void memoryLeavesRoomForWindows() {
        for (int memory : new int[] {2048, 4096, 6144, 8192, 16384, 32768, 65536}) {
            Hardware h = new Hardware("", "", 4, memory, memory / 2, List.of());
            assertTrue(h.recommendedMemory(true) <= memory / 2, memory + " MB");
            assertTrue(h.recommendedMemory(true) <= 4096);
        }
        assertEquals(Hardware.Tier.LOW, new Hardware("", "", 4, 8192, 4000, List.of()).tier());
    }
}
