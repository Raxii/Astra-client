package kaldrun.launcher.ui;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import kaldrun.launcher.game.ClientMod;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.profile.HudMode;
import kaldrun.launcher.profile.Profile;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

/** La versión elegida como protagonista, los modos de juego y una barra fija para jugar. */
final class HomePage {

    /** Se decodifica una sola vez. */
    private static final Image SCENE = picture("home.jpg");
    private static final Map<HudMode, Image> MODES = Map.of(HudMode.BEDWARS, picture("mode-bedwars.jpg"),
            HudMode.SKYWARS, picture("mode-skywars.jpg"), HudMode.PRACTICE, picture("mode-practice.jpg"));
    /** Dónde empieza el dibujo dentro de la imagen; a su izquierda sólo hay fondo. */
    private static final double SCENE_START = 0.5;
    private static final double TEXT_WIDTH = 400;
    private static final double CARD_HEIGHT = 84;

    private final MainWindow window;
    private final Profile profile;
    private final Optional<GameVersion> version;

    HomePage(MainWindow window) {
        this.window = window;
        this.profile = window.services.profiles.selected();
        this.version = window.services.catalog.find(profile.minecraftVersion());
    }

    Region view() {
        StackPane top = new StackPane(scene(), summary());
        VBox.setVgrow(top, Priority.ALWAYS);
        VBox stage = new VBox(top, modes());
        stage.getStyleClass().add("stage");
        VBox.setVgrow(stage, Priority.ALWAYS);
        VBox page = new VBox(stage, dock());
        page.getStyleClass().add("home");
        return page;
    }

    /** Pegada al borde derecho; en ventanas estrechas se sale un poco para no pisar el texto. */
    private static Node scene() {
        ImageView image = new ImageView(SCENE);
        image.setPreserveRatio(true);
        image.setSmooth(true);
        Pane pane = new Pane(image);
        pane.setMinSize(0, 0);
        image.fitHeightProperty().bind(pane.heightProperty());
        DoubleBinding width = image.fitHeightProperty().multiply(SCENE.getWidth() / SCENE.getHeight());
        image.xProperty().bind(Bindings.max(pane.widthProperty().subtract(width), width.multiply(-SCENE_START).add(TEXT_WIDTH)));
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(pane.widthProperty());
        clip.heightProperty().bind(pane.heightProperty());
        pane.setClip(clip);
        return pane;
    }

    private static Image picture(String name) {
        return new Image(HomePage.class.getResource(name).toExternalForm());
    }

    private Node modes() {
        boolean supported = version.filter(GameVersion::kaldrun).isPresent();
        ToggleGroup group = new ToggleGroup();
        HBox cards = new HBox(Ui.M,
                mode(HudMode.BEDWARS, "BedWars", "Recursos y tiempo", supported, group),
                mode(HudMode.SKYWARS, "SkyWars", "Provisiones y estado", supported, group),
                mode(HudMode.PRACTICE, "Practice", "Rendimiento y mira", supported, group));
        cards.getStyleClass().add("modes");
        return cards;
    }

    /** Prepara el HUD del perfil para ese modo. Al quitar la elección vuelve al general. */
    private Node mode(HudMode mode, String name, String description, boolean supported, ToggleGroup group) {
        ImageView image = new ImageView(MODES.get(mode));
        image.setPreserveRatio(true);
        image.setFitHeight(CARD_HEIGHT - 8);
        VBox text = new VBox(Ui.XS, Ui.label(name, "strong"),
                Ui.paragraph(supported ? description : "Disponible en " + String.join(" y ", ClientMod.VERSIONS), "muted", "small"));
        text.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox content = new HBox(Ui.S, image, text);
        content.setMaxHeight(CARD_HEIGHT - 8);
        ToggleButton card = new ToggleButton(null, content);
        card.setMinHeight(CARD_HEIGHT);
        card.setMaxHeight(CARD_HEIGHT);
        card.getStyleClass().add("mode");
        card.setAccessibleText(name + ". HUD: " + description);
        card.setToggleGroup(group);
        card.setMinWidth(0);
        card.setPrefWidth(1); // las tres se reparten el ancho por igual
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        Path folder = window.services.paths.profile(profile.id());
        if (!supported) {
            card.setDisable(true);
            return card;
        }
        card.disableProperty().bind(window.game.busy);
        window.attemptQuietly(() -> {
            card.setSelected(HudMode.read(folder) == mode);
            return null;
        });
        card.setOnAction(e -> {
            if (window.services.launcher.isRunning()) { // el juego guardaría la suya al cerrarse
                window.hubNotice("Con Minecraft abierto, cambia el HUD desde el menú del juego");
            } else {
                window.attempt("No se pudo cambiar el HUD", () -> {
                    (card.isSelected() ? mode : HudMode.GENERAL).select(folder);
                    return null;
                });
            }
            window.show(MainWindow.Page.HOME);
        });
        return card;
    }

    private Node summary() {
        ComboBox<Profile> profiles = new ComboBox<>();
        profiles.getItems().setAll(window.services.profiles.all());
        profiles.setValue(profile);
        profiles.setMaxWidth(Double.MAX_VALUE);
        profiles.disableProperty().bind(window.game.busy);
        profiles.setOnAction(e -> {
            window.attempt("No se pudo cambiar de perfil", () -> {
                window.services.profiles.select(profiles.getValue().id());
                return null;
            });
            window.show(MainWindow.Page.HOME);
        });

        Label state = Ui.label("Comprobando…");
        version.ifPresentOrElse(v -> window.run(() -> window.services.installer.installed(v).isPresent(),
                ready -> state.setText(ready ? "Instalada" : "Sin descargar"),
                e -> state.setText("No se pudo comprobar")), () -> state.setText("Versión desconocida"));

        GridPane facts = new GridPane();
        facts.getStyleClass().add("facts");
        fact(facts, "Perfil", profiles);
        fact(facts, "Incluye", Ui.label(version.map(VersionsPage::contents).orElse("Desconocido")));
        fact(facts, "Memoria", Ui.label(Ui.memory(profile.memoryMb())));
        fact(facts, "Estado", state);

        VBox summary = new VBox(Ui.L,
                new VBox(Ui.label("Minecraft", "muted", "lead"), Ui.label(profile.minecraftVersion(), "display")),
                facts, Ui.button("Cambiar versión", () -> window.show(MainWindow.Page.VERSIONS)));
        summary.setAlignment(Pos.CENTER_LEFT);
        summary.getStyleClass().add("home-summary");
        StackPane.setAlignment(summary, Pos.CENTER_LEFT);
        return summary;
    }

    private static void fact(GridPane facts, String name, Region value) {
        int row = facts.getRowCount();
        Label key = Ui.label(name, "muted");
        key.setMinWidth(96);
        GridPane.setHgrow(value, Priority.ALWAYS);
        facts.addRow(row, key, value);
    }

    private Node dock() {
        boolean available = window.services.accounts.playerName().isPresent();
        Button play = Ui.button("Jugar", () -> window.game.play(profile), "primary", "play");
        Button repair = Ui.button("Reparar", () -> window.game.repair(profile));
        for (Button button : new Button[] {play, repair}) { // las dos descargan el juego: exigen una licencia verificada
            if (available) {
                button.disableProperty().bind(window.game.busy);
            } else {
                button.setDisable(true);
            }
        }

        HBox dock = new HBox(Ui.M, new StackPane(account(), activity()), repair, play);
        HBox.setHgrow(dock.getChildren().getFirst(), Priority.ALWAYS);
        dock.getStyleClass().add("dock");
        return dock;
    }

    /** La cuenta conectada o cómo conectarla. */
    private Node account() {
        Optional<String> player = window.services.accounts.playerName();
        Region content;
        if (player.isPresent()) {
            content = Ui.row(Ui.label(player.get(), "strong"), Ui.button("Cerrar sesión", window::signOut, "quiet"));
        } else {
            Button connect = Ui.button("Conectar cuenta", window::signIn);
            connect.disableProperty().bind(window.signingIn);
            Button cancel = Ui.button("Cancelar", window::cancelSignIn, "quiet");
            cancel.visibleProperty().bind(window.signingIn);
            Label detail = Ui.paragraph("", "muted", "small");
            detail.textProperty().bind(window.signInHint);
            VBox text = new VBox(Ui.label("Conecta tu cuenta para jugar", "strong"), detail);
            text.setAlignment(Pos.CENTER_LEFT);
            content = Ui.row(text, connect, cancel);
        }
        content.visibleProperty().bind(window.game.busy.not());
        return content;
    }

    /** Sustituye a la cuenta mientras se instala o se juega. */
    private Node activity() {
        ProgressBar bar = new ProgressBar();
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.progressProperty().bind(window.game.progress);
        Label status = Ui.label("");
        status.textProperty().bind(window.game.status);
        Button cancel = Ui.button("Cancelar", window.game::cancel, "quiet");
        cancel.visibleProperty().bind(window.game.cancellable);
        VBox activity = new VBox(Ui.XS, Ui.row(status, Ui.spacer(), cancel), bar);
        activity.setAlignment(Pos.CENTER_LEFT);
        activity.visibleProperty().bind(window.game.busy);
        return activity;
    }
}
