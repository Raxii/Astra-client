package kaldrun.launcher.ui;

import com.sun.jna.platform.win32.WinDef.HWND;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import kaldrun.launcher.platform.WebView2;
import kaldrun.launcher.platform.WindowsDesktop;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/** La página de Microsoft en una ventana del launcher. El título dice siempre en qué web se está escribiendo. */
final class LoginWindow {

    /** Este equipo no puede mostrarla: hay que usar el navegador. */
    static final class UnavailableException extends IOException {

        private static final long serialVersionUID = 1L;

        UnavailableException(IOException cause) {
            super(cause.getMessage(), cause);
        }
    }

    private static final String TITLE = "Conectar cuenta";

    private final Stage stage = new Stage();
    private final String answerStart;
    private final CompletableFuture<URI> answer = new CompletableFuture<>();
    private WebView2 browser;

    private LoginWindow(Window owner, boolean dark, Path folder, URI page, URI answerPage) {
        answerStart = answerPage + "?";
        StackPane waiting = new StackPane(Ui.label("Abriendo la página de Microsoft…"));
        waiting.setStyle("-fx-background-color: white;");
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(TITLE);
        stage.getIcons().setAll(MainWindow.icons());
        stage.setResizable(false);
        stage.setScene(new Scene(waiting, 500, 640));
        stage.setOnHiding(e -> { // antes de que se destruya la ventana
            if (browser != null) {
                browser.close();
            }
            answer.completeExceptionally(new InterruptedIOException("Inicio de sesión cancelado"));
        });
        stage.show();
        WindowsDesktop.setDarkTitleBars(dark);
        HWND window = WindowsDesktop.ownWindow(TITLE);
        if (window == null) {
            fail(new IOException("No se encuentra la ventana"));
            return;
        }
        browser = new WebView2(window, folder, page.toString(), this::navigating, this::fail);
        stage.outputScaleXProperty().addListener((o, before, now) -> Platform.runLater(browser::fit));
    }

    /** Abre {@code page} y espera a que lleve a {@code answerPage}, que no llega a mostrarse aunque Edge ya la haya pedido. Fuera del hilo de interfaz. */
    static URI open(Window owner, boolean dark, Path folder, URI page, URI answerPage) throws IOException {
        CompletableFuture<LoginWindow> opened = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                opened.complete(new LoginWindow(owner, dark, folder, page, answerPage));
            } catch (RuntimeException e) {
                opened.completeExceptionally(new UnavailableException(new IOException("No se pudo abrir la ventana", e)));
            }
        });
        try {
            LoginWindow window = opened.get();
            try {
                return window.answer.get();
            } finally {
                Platform.runLater(window.stage::hide);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Inicio de sesión cancelado");
        } catch (ExecutionException e) {
            throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause());
        }
    }

    private boolean navigating(String address) {
        if (address.startsWith(answerStart)) {
            answer.complete(URI.create(address));
            return false;
        }
        String host = URI.create(address).getHost();
        stage.setTitle(host == null ? TITLE : TITLE + " · " + host);
        return true;
    }

    private void fail(IOException cause) {
        answer.completeExceptionally(new UnavailableException(cause));
    }
}
