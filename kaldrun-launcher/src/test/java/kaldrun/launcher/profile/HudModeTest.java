package kaldrun.launcher.profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HudModeTest {

    @TempDir
    Path profile;

    @Test
    void writesWhatTheClientReads() throws IOException {
        assertEquals(HudMode.GENERAL, HudMode.read(profile));
        HudMode.SKYWARS.select(profile);
        assertEquals(HudMode.SKYWARS, HudMode.read(profile));
        assertEquals("{\"format\":1,\"preset\":\"skywars\"}",
                Files.readString(profile.resolve("config/kaldrun/client.json")).replaceAll("\\s", ""));
    }

    @Test
    void recognisesAConfigurationMadeByThePlayer() throws IOException {
        Path file = profile.resolve("config/kaldrun/client.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"format\":1,\"preset\":\"Mi HUD\"}");
        assertNull(HudMode.read(profile));
    }
}
