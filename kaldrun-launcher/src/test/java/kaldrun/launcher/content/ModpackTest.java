package kaldrun.launcher.content;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModpackTest {

    @TempDir
    Path folder;

    private Path pack(String path, Map<String, String> overrides) throws IOException {
        Path file = folder.resolve("p.mrpack");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("modrinth.index.json"));
            zip.write("""
                    {"formatVersion":1,"game":"minecraft","dependencies":{"minecraft":"1.21.1","fabric-loader":"0.16"},
                     "files":[{"path":"%s","downloads":["https://cdn.modrinth.com/x.jar"],"fileSize":3,"hashes":{"sha512":"%s"}}]}
                    """.formatted(path, "a".repeat(128)).getBytes(StandardCharsets.UTF_8));
            for (var e : overrides.entrySet()) {
                zip.putNextEntry(new ZipEntry(e.getKey()));
                zip.write(e.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return file;
    }

    @ParameterizedTest
    @ValueSource(strings = {"../fuera.jar", "mods/../../fuera.jar", "C:/Windows/a.jar", "/mods/a.jar", "kaldrun/content.json",
            "mods/a.exe", "saves/a.jar", "a.jar"})
    void rejectsPathsOutsideTheAllowedFolders(String path) throws IOException {
        Path file = pack(path, Map.of());
        assertThrows(IOException.class, () -> Modpack.read(file));
    }

    @Test
    void copiesConfigurationWithoutProgramsNorOverwritingOptions() throws IOException {
        Modpack pack = Modpack.read(pack("mods/a.jar", Map.of("overrides/config/a.json", "{}", "overrides/x.bat", "x",
                "overrides/options.txt", "fov:1", "overrides/kaldrun/content.json", "{}")));
        assertEquals("1.21.1", pack.minecraft());
        Path profile = Files.createDirectory(folder.resolve("perfil"));
        Files.writeString(profile.resolve("options.txt"), "fov:0");
        pack.extractOverrides(profile);
        assertTrue(Files.exists(profile.resolve("config/a.json")));
        assertFalse(Files.exists(profile.resolve("x.bat")));
        assertFalse(Files.exists(profile.resolve("kaldrun")));
        assertEquals("fov:0", Files.readString(profile.resolve("options.txt")));
    }

    @Test
    void escapingOverrideIsRejected() throws IOException {
        Modpack pack = Modpack.read(pack("mods/a.jar", Map.of("overrides/../../fuera.txt", "x")));
        Path profile = Files.createDirectory(folder.resolve("perfil"));
        assertThrows(Exception.class, () -> pack.extractOverrides(profile));
        assertFalse(Files.exists(folder.getParent().resolve("fuera.txt")));
    }
}
