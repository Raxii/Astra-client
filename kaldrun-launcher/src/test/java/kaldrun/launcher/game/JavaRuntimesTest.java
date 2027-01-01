package kaldrun.launcher.game;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JavaRuntimesTest {

    @TempDir
    Path directory;

    private Path zip(String... names) throws IOException {
        Path zip = directory.resolve("a.zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (String name : names) {
                out.putNextEntry(new ZipEntry(name));
                if (!name.endsWith("/")) {
                    out.write('x');
                }
            }
        }
        return zip;
    }

    @Test
    void removesTopFolder() throws IOException {
        Path target = directory.resolve("java");
        JavaRuntimes.extract(zip("jdk-21/", "jdk-21/release", "jdk-21/bin/javaw.exe"), target);
        assertEquals("x", Files.readString(target.resolve("bin/javaw.exe")));
        assertTrue(Files.exists(target.resolve("release")));
    }

    @Test
    void rejectsEntriesOutsideTarget() throws IOException {
        Path zip = zip("jdk-21/../../fuera.txt");
        assertThrows(IOException.class, () -> JavaRuntimes.extract(zip, directory.resolve("java")));
        assertTrue(Files.notExists(directory.resolve("fuera.txt")));
    }
}
