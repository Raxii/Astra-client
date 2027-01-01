package kaldrun.launcher.profile;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.game.GameVersion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Usa el LOCALAPPDATA de pruebas que fija Gradle. */
class ProfileStoreTest {

    private static final GameVersion OLD = new GameVersion("1.8.9", "2015-12-09", false);

    private AppPaths paths;

    @BeforeEach
    void setUp() throws IOException {
        paths = AppPaths.forCurrentUser("t" + UUID.randomUUID().toString().substring(0, 8));
        paths.createRoot();
    }

    @Test
    void persistsChanges() throws IOException {
        ProfileStore store = new ProfileStore(paths, 3072, 2048);
        assertEquals(1, store.all().size());
        Profile created = store.create("  BedWars ", OLD);
        assertEquals(2048, created.memoryMb());
        store.update(new Profile(created.id(), "SkyWars", created.minecraftVersion(), 4096));

        ProfileStore reopened = new ProfileStore(paths, 3072, 2048);
        assertEquals(2, reopened.all().size());
        assertEquals("SkyWars", reopened.selected().name());
        assertEquals(4096, reopened.selected().memoryMb());
    }

    @Test
    void missingSettingsTakeDefaults() throws IOException {
        Path file = paths.config().resolve("settings.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"hideWhilePlaying\":true}"); // formato anterior
        Settings settings = JsonFiles.read(file, Settings.class).orElseThrow();
        assertEquals(Settings.Theme.SYSTEM, settings.theme());
        assertEquals(Settings.AfterLaunch.CLOSE, settings.afterLaunch());
        JsonFiles.write(file, settings.withAfterLaunch(Settings.AfterLaunch.KEEP_OPEN));
        assertEquals(Settings.AfterLaunch.KEEP_OPEN, JsonFiles.read(file, Settings.class).orElseThrow().afterLaunch());
    }

    @Test
    void choosingVersionReusesItsProfile() throws IOException {
        ProfileStore store = new ProfileStore(paths, 3072, 2048);
        Profile first = store.selected();
        Profile old = store.useVersion(OLD);
        assertEquals("1.8.9", store.selected().minecraftVersion());
        store.select(first.id());
        assertEquals(old, store.useVersion(OLD));
        assertEquals(2, store.all().size());
    }

    @Test
    void deleteRemovesOnlyThatFolder() throws IOException {
        ProfileStore store = new ProfileStore(paths, 3072, 2048);
        Profile keep = store.selected();
        Profile drop = store.create("Otro", OLD);
        for (Profile p : store.all()) {
            Files.createDirectories(paths.profile(p.id()).resolve("saves/mundo"));
        }
        assertTrue(store.delete(drop.id()).complete());
        assertTrue(Files.notExists(paths.profile(drop.id())));
        assertTrue(Files.exists(paths.profile(keep.id()).resolve("saves/mundo")));
        assertThrows(IOException.class, () -> store.delete(keep.id()), "es el último");
    }

    @Test
    void rejectsInvalidValuesAndSurvivesCorruptFile() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> new Profile("../x", "a", "1.8.9", 2048));
        assertThrows(IllegalArgumentException.class, () -> new Profile("x", " ", "1.8.9", 2048));
        assertThrows(IllegalArgumentException.class, () -> new Profile("x", "a", "../1", 2048));
        assertThrows(IllegalArgumentException.class, () -> new Profile("x", "a", "1.8.9", 10));

        Path file = paths.config().resolve("profiles.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"profiles\":[{\"id\":\"../x\"}]}");
        assertEquals(1, new ProfileStore(paths, 3072, 2048).all().size());
        assertTrue(Files.exists(file.resolveSibling("profiles.json.corrupt")));
    }
}
