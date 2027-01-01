package kaldrun.launcher.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppPathsTest {

    @TempDir
    Path localAppData;

    @Test
    void rootIsDirectChildOfLocalAppData() {
        AppPaths paths = AppPaths.of(localAppData.toString(), "Producto 1");
        assertEquals(localAppData.resolve("Producto 1"), paths.root());
        assertTrue(paths.javafxCache().startsWith(paths.root()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", ".", "..", "a/b", "a\\b", "..\\Documents", "C:", "C:\\Windows", "a.", "a ", "a*"})
    void rejectsNamesThatCouldEscape(String name) {
        assertThrows(IllegalArgumentException.class, () -> AppPaths.of(localAppData.toString(), name));
    }

    @Test
    void rejectsMissingOrRelativeLocalAppData() {
        assertThrows(IllegalStateException.class, () -> AppPaths.of(null, "P"));
        assertThrows(IllegalStateException.class, () -> AppPaths.of("", "P"));
        assertThrows(IllegalStateException.class, () -> AppPaths.of("relativa", "P"));
    }

    @Test
    void createRootIsRepeatable() throws IOException {
        AppPaths paths = AppPaths.of(localAppData.toString(), "P");
        paths.createRoot();
        Files.writeString(paths.root().resolve("dato"), "x");
        paths.createRoot();
        assertTrue(Files.exists(paths.marker()));
    }

    @Test
    void keepsDataSavedUnderThePreviousName() throws IOException {
        AppPaths previous = AppPaths.of(localAppData.toString(), "Antes");
        AppPaths paths = AppPaths.of(localAppData.toString(), "Ahora");
        previous.createRoot();
        Files.writeString(previous.root().resolve("mundo"), "x");

        paths.adopt(previous);
        paths.createRoot();

        assertEquals("x", Files.readString(paths.root().resolve("mundo")));
        assertTrue(Files.notExists(previous.root()));
    }

    @Test
    void leavesThePreviousFolderAloneWhenItIsForeignOrThereIsNewData() throws IOException {
        AppPaths previous = AppPaths.of(localAppData.toString(), "Antes");
        AppPaths paths = AppPaths.of(localAppData.toString(), "Ahora");
        Files.createDirectory(previous.root());
        paths.adopt(previous);
        assertTrue(Files.notExists(paths.root()));

        previous.createRoot();
        paths.createRoot();
        paths.adopt(previous);
        assertTrue(previous.isOwned() && paths.isOwned());
    }

    @Test
    void refusesToAdoptForeignFolder() throws IOException {
        AppPaths paths = AppPaths.of(localAppData.toString(), "P");
        Files.createDirectory(paths.root());
        Files.writeString(paths.root().resolve("ajeno.txt"), "x");
        assertThrows(IOException.class, paths::createRoot);
        assertTrue(Files.notExists(paths.marker()));
    }
}
