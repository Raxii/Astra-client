package kaldrun.launcher.game;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameExitTest {

    @TempDir
    Path directory;

    /** Mensaje real de Java 21 al pedir más memoria de la que admite. */
    @Test
    void recognisesLackOfMemoryAtTheEndOfALongLog() throws Exception {
        Path log = directory.resolve("game.log");
        Files.writeString(log, "x".repeat(300_000) + "\nError occurred during initialization of VM\n"
                + "Could not reserve enough space for 1048574951424KB object heap\n");
        assertTrue(GameExit.explain(log, 1).contains("Falta memoria"));
    }

    @Test
    void normalOutputHasNoCause() {
        assertEquals("", GameExit.cause("[Render thread/INFO]: OpenGL debug logging enabled\nBackend library: LWJGL version 3.3.3"));
    }

    @Test
    void withoutLogOnlyTheCodeIsShown() {
        assertTrue(GameExit.explain(directory.resolve("no-existe.log"), 7).startsWith("Minecraft se cerró con un error (código 7). El detalle"));
    }
}
