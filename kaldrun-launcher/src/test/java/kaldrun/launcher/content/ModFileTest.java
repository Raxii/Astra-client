package kaldrun.launcher.content;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModFileTest {

    @TempDir
    Path folder;

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            ">=1.21 <1.21.2      | 1.21.1               | true",
            ">=1.21 <1.21.2      | 1.21.2               | false",
            "~1.20.1             | 1.20.4               | true",
            "~1.20.1             | 1.21                 | false",
            "^1.20               | 1.21.1               | true",
            "1.21.x              | 1.21.11              | true",
            "1.21.x              | 1.2                  | false",
            "*                   | 0.0.1                | true",
            "1.21.1              | 1.21.1               | true",
            ">=0.6.0             | 0.6.0-beta.2         | false",
            ">=0.6.0-beta.1      | 0.6.0-beta.2         | true",
            ">=0.6.0             | 0.6.13+mc1.21.1      | true",
            "<0.5                | 0.10.0               | false"})
    void versionRanges(String range, String version, boolean expected) {
        assertEquals(expected, VersionRange.matches(range, version));
    }

    @Test
    void readsNestedModsAndReportsProblems() throws IOException {
        Path inner = jar("inner.jar", "{\"id\":\"inner\",\"version\":\"2.0\",\"provides\":[\"alias\"]}", null);
        Path outer = jar("outer.jar", """
                {"id":"outer","name":"Outer","version":"1.0","depends":{"minecraft":">=1.21","java":">=99","fabric-rendering-v1":"*"},
                 "breaks":{"rival":"<3"},"jars":[{"file":"META-INF/jars/inner.jar"}]}""", inner);
        ModFile mod = ModFile.read(outer);
        Map<String, String> loaded = new HashMap<>(Map.of("minecraft", "1.21.1", "fabric-api", "1"));
        mod.collect(loaded);
        assertEquals("2.0", loaded.get("alias"));
        assertNull(mod.problem(loaded));
        loaded.put("rival", "2.9");
        assertTrue(mod.problem(loaded).contains("rival"));
        loaded.remove("rival");
        loaded.put("minecraft", "1.20.1");
        assertTrue(mod.problem(loaded).contains("minecraft"));
    }

    @Test
    void rejectsOtherFiles() throws IOException {
        Path text = Files.writeString(folder.resolve("a.jar"), "no es un zip");
        assertThrows(IOException.class, () -> ModFile.read(text));
        assertThrows(IOException.class, () -> PackInfo.require(ContentType.RESOURCE_PACK, jar("b.zip", "{\"id\":\"x\"}", null)));
        assertThrows(IOException.class, () -> PackInfo.require(ContentType.SHADER, jar("c.zip", "{\"id\":\"x\"}", null)));
        assertThrows(IOException.class, () -> PackInfo.require(ContentType.MOD, folder.resolve("falta.jar")));
    }

    private Path jar(String name, String json, Path nested) throws IOException {
        Path file = folder.resolve(name);
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write(json.getBytes(StandardCharsets.UTF_8));
            if (nested != null) {
                zip.putNextEntry(new ZipEntry("META-INF/jars/" + nested.getFileName()));
                zip.write(Files.readAllBytes(nested));
            }
        }
        return file;
    }
}
