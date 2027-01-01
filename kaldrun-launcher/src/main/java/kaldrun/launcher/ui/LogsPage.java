package kaldrun.launcher.ui;

import javafx.scene.control.TextArea;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Final de los registros del juego y del launcher. */
final class LogsPage {

    private enum Source {
        GAME("Minecraft"), LAUNCHER("Launcher");

        final String title;

        Source(String title) {
            this.title = title;
        }
    }

    private static final int TAIL = 128 * 1024;

    private final MainWindow window;
    private final TextArea text = new TextArea();

    LogsPage(MainWindow window) {
        this.window = window;
    }

    Region view() {
        text.setEditable(false);
        text.getStyleClass().add("mono");
        VBox.setVgrow(text, Priority.ALWAYS);
        load(Source.GAME);
        return Ui.page("Registros", "Revísalos antes de compartirlos con alguien.",
                Ui.row(Ui.segmented(Source.values(), Source.GAME, s -> s.title, null, this::load), Ui.spacer(),
                        Ui.button("Abrir carpeta", () -> window.openFolder(window.services.paths.logs())),
                        Ui.button("Volver a Ajustes", () -> window.show(MainWindow.Page.SETTINGS), "quiet")), text);
    }

    private void load(Source source) {
        Path file = source == Source.GAME ? window.services.launcher.gameLog()
                : window.services.paths.logs().resolve("launcher.0.log");
        window.run(() -> tail(file), content -> {
            text.setText(content);
            text.positionCaret(content.length());
        }, e -> text.setText("No se pudo leer el registro: " + e.getMessage()));
    }

    private static String tail(Path file) throws IOException {
        if (!Files.exists(file)) {
            return "Todavía no hay registros.";
        }
        try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
            long start = Math.max(0, in.length() - TAIL);
            byte[] bytes = new byte[(int) (in.length() - start)];
            in.seek(start);
            in.readFully(bytes);
            return bytes.length == 0 ? "El registro está vacío." : new String(bytes, StandardCharsets.UTF_8);
        }
    }
}
