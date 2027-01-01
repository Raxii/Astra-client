package kaldrun.launcher.data;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataCleanerTest {

    @TempDir
    Path localAppData;
    private AppPaths paths;

    @BeforeEach
    void setUp() throws IOException {
        paths = AppPaths.of(localAppData.toString(), "Producto");
        paths.createRoot();
    }

    @Test
    void removesEverythingAndKeepsNeighbours() throws IOException {
        Path world = Files.createDirectories(paths.root().resolve("game/saves/Mundo ñ"));
        Files.writeString(world.resolve("level.dat"), "x");
        Path neighbour = Files.createDirectory(localAppData.resolve("Producto2"));
        Files.writeString(neighbour.resolve("ajeno.txt"), "x");

        var report = DataCleaner.clean(paths);

        assertTrue(report.complete());
        assertTrue(Files.notExists(paths.root()));
        assertTrue(Files.exists(neighbour.resolve("ajeno.txt")));
    }

    @Test
    void isIdempotent() throws IOException {
        assertTrue(DataCleaner.clean(paths).complete());
        assertTrue(DataCleaner.clean(paths).complete());
    }

    @Test
    void refusesFolderWithoutMarker() throws IOException {
        Files.delete(paths.marker());
        Path file = Files.writeString(paths.root().resolve("dato"), "x");
        assertThrows(IOException.class, () -> DataCleaner.clean(paths));
        assertTrue(Files.exists(file));
    }

    @Test
    void removesJunctionWithoutTouchingItsTarget() throws Exception {
        Path external = Files.createDirectory(localAppData.resolve("Documentos"));
        Path precious = Files.writeString(external.resolve("importante.txt"), "x");
        junction(paths.root().resolve("enlace"), external);

        assertTrue(DataCleaner.clean(paths).complete());
        assertTrue(Files.exists(precious));
    }

    @Test
    void refusesWhenRootItselfIsJunction() throws Exception {
        DataCleaner.clean(paths);
        Path external = Files.createDirectory(localAppData.resolve("Externa"));
        Files.createFile(external.resolve(AppPaths.MARKER_NAME));
        junction(paths.root(), external);

        assertThrows(IOException.class, () -> DataCleaner.clean(paths));
        assertTrue(Files.exists(external.resolve(AppPaths.MARKER_NAME)));
    }

    @Test
    void removesReadOnlyFiles() throws IOException {
        Path file = Files.writeString(paths.root().resolve("solo-lectura"), "x");
        Files.setAttribute(file, "dos:readonly", true);
        assertTrue(DataCleaner.clean(paths).complete());
    }

    @Test
    void reportsLockedFileAndAllowsRetry() throws IOException {
        Path logs = Files.createDirectory(paths.root().resolve("logs"));
        Path locked = Files.writeString(logs.resolve("abierto.log"), "x");
        // RandomAccessFile abre sin FILE_SHARE_DELETE: Windows impide borrar el archivo.
        try (var handle = new RandomAccessFile(locked.toFile(), "rw")) {
            assertEquals(1, handle.length());
            var report = DataCleaner.clean(paths);
            assertFalse(report.complete());
            assertEquals(1, report.failures().size());
            assertEquals(locked, report.failures().getFirst().path());
        }
        assertTrue(DataCleaner.clean(paths).complete());
    }

    @Test
    void deleteInsideStaysInsideAndRejectsLinks() throws Exception {
        Path external = Files.createDirectories(localAppData.resolve("Externa/hija"));
        junction(paths.root().resolve("enlace"), external.getParent());
        assertThrows(IllegalArgumentException.class, () -> DataCleaner.deleteInside(paths, external));
        assertThrows(IllegalArgumentException.class, () -> DataCleaner.deleteInside(paths, paths.root()));
        assertThrows(IOException.class,
                () -> DataCleaner.deleteInside(paths, paths.root().resolve("enlace/hija")));
        assertTrue(Files.exists(external));
        assertTrue(DataCleaner.deleteInside(paths, paths.root().resolve("no-existe")).complete());
    }

    @Test
    void secondInstanceIsDetected() throws IOException {
        InstanceLock first = InstanceLock.acquire(paths).orElseThrow();
        assertTrue(InstanceLock.acquire(paths).isEmpty());
        first.close();
        InstanceLock.acquire(paths).orElseThrow().close();
    }

    private static void junction(Path link, Path target) throws Exception {
        Process p = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), target.toString())
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        assertEquals(0, p.waitFor(), "mklink /J");
    }
}
