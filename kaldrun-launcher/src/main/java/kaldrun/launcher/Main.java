package kaldrun.launcher;

import javafx.application.Application;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.InstanceLock;

import javax.swing.JOptionPane;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/** Punto de entrada. Prepara la carpeta de datos antes de que JavaFX o JNA escriban nada en disco. */
public final class Main {

    /** Nombre de la carpeta de datos hasta la versión 0.7.0. */
    private static final String PREVIOUS_DIR = "ASTRAL";

    /** Tres archivos de 512 KB como máximo. */
    private static final int LOG_BYTES = 512 * 1024;
    private static final int LOG_FILES = 3;

    private Main() {
    }

    @SuppressWarnings("try") // el bloqueo sólo tiene que seguir abierto
    public static void main(String[] args) {
        BuildInfo info = BuildInfo.load();
        try {
            AppPaths paths = AppPaths.forCurrentUser(info.productDir());
            if (args.length == 2 && args[0].equals(CleanData.OPTION)) {
                System.exit(CleanData.run(paths, Path.of(args[1])));
            }
            paths.adopt(AppPaths.forCurrentUser(PREVIOUS_DIR));
            paths.createRoot();
            Optional<InstanceLock> lock = InstanceLock.acquire(paths);
            if (lock.isEmpty()) {
                fail(info, info.productName() + " ya está abierto.");
                return;
            }
            try (InstanceLock held = lock.get()) {
                startLogging(paths);
                // Por defecto JavaFX y JNA extraen sus DLL en la carpeta del usuario y en %TEMP%,
                // donde quedarían como residuo tras desinstalar.
                System.setProperty("javafx.cachedir", paths.javafxCache().toString());
                Files.createDirectories(paths.temp());
                System.setProperty("java.io.tmpdir", paths.temp().toString());
                System.setProperty("jna.tmpdir", paths.temp().toString());
                Application.launch(LauncherApp.class, args);
            }
        } catch (IOException | RuntimeException e) {
            Logger.getLogger("kaldrun").log(Level.SEVERE, "No se pudo iniciar", e);
            fail(info, "No se pudo iniciar " + info.productName() + ".\n\n" + e.getMessage());
        }
    }

    private static void startLogging(AppPaths paths) throws IOException {
        Files.createDirectories(paths.logs());
        // En el patrón, "%" es especial y la barra invertida no se admite como separador.
        String pattern = paths.logs().toString().replace('\\', '/').replace("%", "%%") + "/launcher.%g.log";
        FileHandler handler = new FileHandler(pattern, LOG_BYTES, LOG_FILES, true);
        handler.setEncoding("UTF-8");
        handler.setFormatter(new SimpleFormatter());
        Logger.getLogger("kaldrun").addHandler(handler);
    }

    /** Usa Swing porque JavaFX todavía no tiene dónde extraer sus bibliotecas. */
    private static void fail(BuildInfo info, String message) {
        JOptionPane.showMessageDialog(null, message, info.productName(), JOptionPane.ERROR_MESSAGE);
    }
}
