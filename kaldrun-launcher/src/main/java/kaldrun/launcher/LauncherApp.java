package kaldrun.launcher;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.ui.MainWindow;

import java.io.IOException;

/** Ventana principal del launcher. */
public final class LauncherApp extends Application {

    private MainWindow window;

    @Override
    public void start(Stage stage) throws IOException {
        BuildInfo info = BuildInfo.load();
        Services services = new Services(info, AppPaths.forCurrentUser(info.productDir()));
        window = new MainWindow(services, getHostServices(), stage);

        stage.setTitle(info.productName());
        stage.setMinWidth(980);
        stage.setMinHeight(640);
        stage.setScene(new Scene(window.root(), 1180, 720));
        stage.getIcons().setAll(MainWindow.icons());
        window.applyTheme();
        stage.show();
        window.shown();
    }

    @Override
    public void stop() {
        if (window != null) {
            window.close();
        }
    }
}
