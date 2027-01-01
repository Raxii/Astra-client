package kaldrun.launcher.ui;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Scene;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.util.Duration;
import kaldrun.launcher.platform.WindowsDesktop;
import kaldrun.launcher.profile.Settings.Theme;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Aplica el tema a toda la ventana. Los valores de color viven sólo en light-theme.css y dark-theme.css;
 * launcher.css define la forma de los componentes y nunca contiene colores propios.
 */
final class ThemeManager {

    private static final Logger LOG = Logger.getLogger("kaldrun.ui");
    private static final Duration CROSSFADE = Duration.millis(160);
    private static final Duration SYSTEM_CHECK = Duration.seconds(2);

    static {
        for (String font : List.of("Inter-Regular", "Inter-SemiBold", "InterDisplay-SemiBold", "JetBrainsMono-Regular")) {
            // Desde el flujo: la variante con URL falla si la carpeta de instalación contiene espacios.
            try (InputStream in = ThemeManager.class.getResourceAsStream("fonts/" + font + ".ttf")) {
                if (Font.loadFont(in, 14) == null) {
                    LOG.warning("No se pudo cargar la tipografía " + font);
                }
            } catch (IOException e) {
                LOG.log(Level.WARNING, "No se pudo leer la tipografía " + font, e);
            }
        }
    }

    private final StackPane root;
    /** JavaFX 21 no avisa de los cambios de tema de Windows; leer un valor del registro es inapreciable. */
    private final Timeline systemWatcher = new Timeline(new KeyFrame(SYSTEM_CHECK, e -> apply()));
    private Theme theme = Theme.SYSTEM;
    private Boolean dark;

    ThemeManager(StackPane root) {
        this.root = root;
        systemWatcher.setCycleCount(Animation.INDEFINITE);
    }

    void set(Theme value) {
        theme = value;
        if (value == Theme.SYSTEM) {
            systemWatcher.play();
        } else {
            systemWatcher.stop();
        }
        apply();
    }

    boolean isDark() {
        return Boolean.TRUE.equals(dark);
    }

    /** Hojas de estilo del tema activo, para ventanas secundarias. */
    List<String> stylesheets() {
        return List.of(sheet("launcher.css"), sheet(isDark() ? "dark-theme.css" : "light-theme.css"));
    }

    void stop() {
        systemWatcher.stop();
    }

    /** Vuelve a aplicar el tema a la escena, por ejemplo al mostrarla por primera vez. */
    void apply() {
        boolean wanted = theme == Theme.DARK || theme == Theme.SYSTEM && WindowsDesktop.usesDarkTheme();
        Scene scene = root.getScene();
        if (scene == null || dark != null && dark == wanted && !scene.getStylesheets().isEmpty()) {
            return;
        }
        boolean animate = dark != null && scene.getWindow() != null && WindowsDesktop.animationsEnabled();
        ImageView before = animate ? new ImageView(root.snapshot(null, null)) : null;
        dark = wanted;
        scene.getStylesheets().setAll(stylesheets());
        if (scene.getWindow() != null) {
            WindowsDesktop.setDarkTitleBars(wanted);
        }
        if (before != null) {
            before.setMouseTransparent(true);
            before.setManaged(false);
            root.getChildren().add(before);
            FadeTransition fade = new FadeTransition(CROSSFADE, before);
            fade.setToValue(0);
            fade.setOnFinished(e -> root.getChildren().remove(before));
            fade.play();
        }
    }

    private static String sheet(String name) {
        return ThemeManager.class.getResource(name).toExternalForm();
    }
}
