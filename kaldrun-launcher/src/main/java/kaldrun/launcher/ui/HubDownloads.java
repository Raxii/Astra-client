package kaldrun.launcher.ui;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import kaldrun.launcher.content.DownloadQueue;
import kaldrun.launcher.content.DownloadQueue.Job;
import kaldrun.launcher.content.DownloadQueue.Past;
import kaldrun.launcher.content.DownloadQueue.State;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Cola de descargas con datos reales de cada una. */
final class HubDownloads {

    private final MainWindow window;
    private final DownloadQueue queue;
    private final List<Runnable> rows = new ArrayList<>();
    private int shown = -1;

    HubDownloads(MainWindow window) {
        this.window = window;
        this.queue = window.services.downloads;
    }

    Region view() {
        VBox active = new VBox();
        VBox history = new VBox();
        VBox view = new VBox(Ui.section("En curso", active), Ui.section("Historial", history));
        refresh(active, history);
        // Sólo mientras la pantalla está a la vista.
        Timeline timer = new Timeline(new KeyFrame(Duration.millis(250), e -> refresh(active, history)));
        timer.setCycleCount(Timeline.INDEFINITE);
        view.sceneProperty().addListener((o, before, scene) -> {
            if (scene == null) {
                timer.stop();
            } else {
                timer.play();
            }
        });
        return view;
    }

    private static boolean pending(Job job) {
        return job.state() != State.DONE && job.state() != State.CANCELLED;
    }

    private void refresh(VBox active, VBox history) {
        List<Job> jobs = new ArrayList<>(queue.jobs().stream().filter(HubDownloads::pending).toList());
        List<Past> past = queue.history();
        int signature = 31 * jobs.hashCode() + past.hashCode();
        if (signature != shown) {
            shown = signature;
            rows.clear();
            Collections.reverse(jobs);
            active.getChildren().setAll(jobs.stream().map(this::row).toList());
            if (jobs.isEmpty()) {
                active.getChildren().add(Ui.label("No hay descargas en curso.", "muted"));
            }
            history.getChildren().clear();
            past.stream().limit(20).forEach(p -> history.getChildren().add(pastRow(p)));
            history.getChildren().add(past.isEmpty() ? Ui.label("Vacío.", "muted") : Ui.button("Borrar historial", () ->
                    window.attempt("No se pudo borrar el historial", () -> {
                        queue.clearHistory();
                        return null;
                    }), "quiet"));
        }
        rows.forEach(Runnable::run);
    }

    private HBox row(Job job) {
        ProgressBar bar = new ProgressBar();
        bar.setMaxWidth(Double.MAX_VALUE);
        Label status = Ui.label("", "muted", "small");
        VBox text = new VBox(Ui.XS, Ui.label(job.title, "strong"), bar, status);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button toggle = Ui.button("", () -> {
            if (job.state() == State.PAUSED || job.state() == State.FAILED) {
                queue.resume(job);
            } else {
                queue.pause(job);
            }
        }, "quiet");
        Button cancel = Ui.button("Cancelar", () -> queue.cancel(job), "quiet");
        rows.add(() -> {
            bar.setProgress(job.total() > 0 ? (double) job.done() / job.total() : job.state() == State.RUNNING ? -1 : 0);
            status.setText(describe(job));
            toggle.setText(job.state() == State.PAUSED ? "Continuar" : job.state() == State.FAILED ? "Reintentar" : "Pausar");
            toggle.setDisable(job.installing());
            cancel.setDisable(job.installing());
        });
        HBox row = Ui.row(text, toggle, cancel);
        row.setSpacing(Ui.M);
        row.getStyleClass().add("content-row");
        return row;
    }

    static String describe(Job job) {
        String amount = job.total() > 0 ? Ui.size(job.done()) + " de " + Ui.size(job.total()) : "";
        return switch (job.state()) {
            case WAITING -> "En espera";
            case PAUSED -> "En pausa" + (amount.isEmpty() ? "" : "   ·   " + amount);
            case FAILED -> job.error();
            case RUNNING -> {
                if (job.installing()) {
                    yield "Instalando…";
                }
                if (amount.isEmpty()) {
                    yield "Preparando…";
                }
                String speed = job.speed() > 0 ? "   ·   %.1f MB/s".formatted(job.speed() / 1e6) : "";
                long left = job.secondsLeft();
                yield amount + speed + (left < 0 ? "" : left < 60 ? "   ·   quedan " + left + " s" : "   ·   quedan " + left / 60 + " min");
            }
            case DONE -> "Instalado";
            case CANCELLED -> "Cancelado";
        };
    }

    private static HBox pastRow(Past past) {
        Label state = Ui.label(switch (past.state()) {
            case DONE -> "Instalado";
            case CANCELLED -> "Cancelado";
            default -> "Falló";
        }, past.state() == State.DONE ? "muted" : "warning", "small");
        HBox row = Ui.row(Ui.label(past.title()), Ui.spacer(), Ui.label(Ui.size(past.bytes()), "muted", "small"), state,
                Ui.label(HubCatalog.date(past.date()), "muted", "small"));
        row.setSpacing(Ui.M);
        row.getStyleClass().add("content-row");
        return row;
    }
}
