package kaldrun.launcher.ui;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import kaldrun.launcher.Services;
import kaldrun.launcher.account.AuthException;
import kaldrun.launcher.content.DownloadQueue;
import kaldrun.launcher.game.GameExit;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.game.InstalledGame;
import kaldrun.launcher.game.Session;
import kaldrun.launcher.platform.WindowsDesktop;
import kaldrun.launcher.performance.Graphics;
import kaldrun.launcher.performance.Hardware;
import kaldrun.launcher.performance.PerformanceEngine;
import kaldrun.launcher.profile.Profile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/** Instala e inicia el juego. Su estado sobrevive a los cambios de pantalla. */
final class GameSession {

    private static final long UPDATE_INTERVAL = TimeUnit.MILLISECONDS.toNanos(80);

    /** Cierto durante la instalación y mientras Minecraft está abierto. */
    final BooleanProperty busy = new SimpleBooleanProperty();
    final BooleanProperty cancellable = new SimpleBooleanProperty();
    final StringProperty status = new SimpleStringProperty("");
    /** Negativo si no se conoce el total. */
    final DoubleProperty progress = new SimpleDoubleProperty();

    private static final Logger LOG = Logger.getLogger("kaldrun.game");
    private final MainWindow window;
    private volatile Thread worker;
    private volatile long lastUpdate;
    private volatile String lastStage = "";

    GameSession(MainWindow window) {
        this.window = window;
    }

    /** Sin una cuenta con licencia comprobada no se descarga ni se inicia Minecraft. */
    private Session requireSession(boolean offline) throws IOException, AuthException {
        Platform.runLater(() -> {
            progress.set(-1);
            status.set("Comprobando tu cuenta…");
        });
        return offline ? window.services.accounts.sessionToPlay() : window.services.accounts.session();
    }

    void play(Profile profile) {
        start("No se pudo iniciar Minecraft", () -> {
            Services s = window.services;
            Session session = requireSession(true);
            GameVersion version = version(profile);
            var installed = s.installer.installed(version);
            if (session.isOffline() && installed.isEmpty()) {
                throw new IOException("Sin Internet sólo se puede jugar a versiones ya descargadas, y Minecraft " + version + " no lo está.");
            }
            InstalledGame game = installed.isPresent() ? installed.get() : s.installer.install(version, false, this::report);
            game = game.withMods(prepare(profile, version));
            Process started = s.launcher.start(game, profile, session);
            Platform.runLater(() -> {
                cancellable.set(false);
                progress.set(-1);
                status.set("Abriendo Minecraft " + version + (session.isOffline() ? " sin conexión: sólo un jugador…" : "…"));
            });
            if (waitForWindow(started)) {
                Platform.runLater(() -> gameOpened(version));
            }
            int code = started.waitFor();
            Platform.runLater(() -> window.setMinimized(false));
            if (code != 0) {
                throw new IOException(GameExit.explain(s.launcher.gameLog(), code));
            }
        });
    }

    /** Gráficos de la primera partida y mods de rendimiento. */
    private List<Path> prepare(Profile profile, GameVersion version) throws IOException {
        Services s = window.services;
        if (!Files.exists(s.paths.profile(profile.id()).resolve("options.txt"))) { // primera partida del perfil
            s.applyGraphics(profile, version, Graphics.recommended(Hardware.detect().tier()));
        }
        PerformanceEngine.Loadout mods = s.performance.prepare(profile, version, false, this::report);
        if (!mods.notes().isEmpty()) {
            LOG.info(String.join("\n", mods.notes()));
            Platform.runLater(() -> window.hubNotice(mods.notes().getFirst()));
        }
        return mods.jars();
    }

    void repair(Profile profile) {
        start("No se pudo reparar la instalación", () -> {
            requireSession(false); // descargar el juego exige una licencia verificada
            window.services.installer.install(version(profile), true, this::report);
            window.services.performance.prepare(profile, version(profile), true, this::report);
        });
    }

    void cancel() {
        Thread t = worker;
        if (t != null && cancellable.get()) {
            t.interrupt();
        }
    }

    /**
     * Espera a que se vea la ventana del juego. Cerrar antes el launcher ocultaría un fallo de arranque.
     *
     * @return falso si el proceso terminó sin llegar a abrirla
     */
    private static boolean waitForWindow(Process process) throws InterruptedException {
        while (!process.waitFor(300, TimeUnit.MILLISECONDS)) {
            if (WindowsDesktop.hasVisibleWindow(process.pid())) {
                return true;
            }
        }
        return false;
    }

    private void gameOpened(GameVersion version) {
        status.set("Minecraft " + version + " está abierto");
        switch (window.services.settings().afterLaunch()) {
            case CLOSE -> {
                if (window.services.downloads.jobs().stream().anyMatch(j -> j.state() == DownloadQueue.State.RUNNING)) {
                    window.setMinimized(true); // cerrar cancelaría las descargas
                } else {
                    Platform.exit();
                }
            }
            case MINIMIZE -> window.setMinimized(true);
            case KEEP_OPEN -> { }
        }
    }

    private GameVersion version(Profile profile) throws IOException {
        return window.services.catalog.find(profile.minecraftVersion()).orElseThrow(() -> new IOException(
                "No se encuentra Minecraft " + profile.minecraftVersion() + " en la lista de versiones."));
    }

    private interface Job {
        void run() throws Exception;
    }

    private void start(String failure, Job job) {
        if (busy.get()) {
            return;
        }
        busy.set(true);
        cancellable.set(true);
        window.run(() -> {
            worker = Thread.currentThread();
            try {
                job.run();
            } finally {
                worker = null;
            }
            return null;
        }, done -> finish(), e -> {
            finish();
            window.error(failure, e);
        });
    }

    private void finish() {
        busy.set(false);
        cancellable.set(false);
        status.set("");
        window.refresh(MainWindow.Page.HOME);
    }

    /** Llega una vez por archivo, miles en total: se limita para no saturar la interfaz. */
    private void report(String stage, long done, long total) {
        long now = System.nanoTime();
        if (stage.equals(lastStage) && done < total && now - lastUpdate < UPDATE_INTERVAL) {
            return;
        }
        lastUpdate = now;
        lastStage = stage;
        String text = total > 1_000_000 ? stage + "  ·  " + Ui.size(done) + " de " + Ui.size(total) : stage;
        double value = total > 0 ? (double) done / total : -1;
        Platform.runLater(() -> {
            status.set(text);
            progress.set(value);
        });
    }
}
