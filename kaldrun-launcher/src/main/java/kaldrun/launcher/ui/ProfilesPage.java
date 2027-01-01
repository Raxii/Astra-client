package kaldrun.launcher.ui;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.performance.Graphics.Preset;
import kaldrun.launcher.profile.Profile;
import kaldrun.launcher.profile.ProfileStore;

import java.io.IOException;
import java.util.stream.Collectors;

/** Lista de perfiles a la izquierda y, a la derecha, las opciones del activo. */
final class ProfilesPage {

    private static final String RECOMMENDED = "Gráficos recomendados";
    private static final String AUTOMATIC = "La que elija Minecraft";

    private final MainWindow window;
    private final ProfileStore profiles;

    ProfilesPage(MainWindow window) {
        this.window = window;
        this.profiles = window.services.profiles;
    }

    Region view() {
        HBox columns = new HBox(Ui.XL, list(), editor(profiles.selected()));
        VBox.setVgrow(columns, Priority.ALWAYS);
        return Ui.page("Perfiles", "Cada perfil tiene sus propios mundos, mods, capturas y opciones.", columns);
    }

    private Node list() {
        VBox list = new VBox(Ui.XS);
        list.setMinWidth(260);
        list.setMaxWidth(260);
        ToggleGroup group = new ToggleGroup();
        for (Profile profile : profiles.all()) {
            ToggleButton item = new ToggleButton(null, new VBox(Ui.label(profile.name(), "strong"),
                    Ui.label("Minecraft " + profile.minecraftVersion(), "muted", "small")));
            item.getStyleClass().add("list-item");
            item.setAccessibleText(profile.name() + ", Minecraft " + profile.minecraftVersion());
            item.setMaxWidth(Double.MAX_VALUE);
            item.setToggleGroup(group);
            item.setSelected(profile.id().equals(profiles.selected().id()));
            item.disableProperty().bind(window.game.busy);
            item.setOnAction(e -> save("No se pudo cambiar de perfil", () -> {
                profiles.select(profile.id());
                return null;
            }));
            list.getChildren().add(item);
        }

        TextField name = new TextField();
        name.setPromptText("Nombre del perfil nuevo");
        ComboBox<GameVersion> version = new ComboBox<>();
        version.getItems().setAll(window.services.catalog.all());
        version.setValue(window.services.catalog.find(profiles.selected().minecraftVersion())
                .orElse(version.getItems().getFirst()));
        ComboBox<String> style = new ComboBox<>();
        style.getItems().add(RECOMMENDED);
        for (Preset preset : Preset.values()) {
            style.getItems().add("Gráficos: " + PerformancePage.name(preset));
        }
        style.setValue(RECOMMENDED);
        style.setMaxWidth(Double.MAX_VALUE);
        Button create = Ui.button("Crear", () -> save("No se pudo crear el perfil",
                () -> create(name.getText(), version.getValue(), style.getValue())));
        create.disableProperty().bind(name.textProperty().isEmpty().or(window.game.busy));
        VBox creator = new VBox(Ui.S, name, style, Ui.row(version, Ui.spacer(), create));
        creator.getStyleClass().add("ruled");
        list.getChildren().addAll(creator);
        return list;
    }

    private Profile create(String name, GameVersion version, String style) throws IOException {
        Profile created = profiles.create(name, version);
        for (Preset preset : Preset.values()) {
            if (style.endsWith(PerformancePage.name(preset))) {
                window.services.applyGraphics(created, version, preset);
            }
        }
        return created;
    }

    private Node editor(Profile profile) {
        TextField name = new TextField(profile.name());
        name.setMaxWidth(320);

        ComboBox<String> resolution = new ComboBox<>();
        resolution.getItems().setAll(AUTOMATIC, "1280x720", "1366x768", "1600x900", "1920x1080");
        resolution.setValue(profile.resolution() == null ? AUTOMATIC : profile.resolution());

        Button save = Ui.button("Guardar cambios", () -> save("No se pudo guardar el perfil", () -> {
            profiles.update(profile.with(name.getText(),
                    AUTOMATIC.equals(resolution.getValue()) ? null : resolution.getValue()));
            return null;
        }), "primary");
        Button delete = Ui.button("Eliminar perfil", () -> delete(profile), "danger");
        delete.setDisable(profiles.all().size() == 1);

        VBox editor = new VBox(
                Ui.section("Nombre", name),
                Ui.section("Versión", Ui.label("Minecraft " + profile.minecraftVersion()),
                        Ui.paragraph("No se puede cambiar: abrir un mundo con una versión anterior puede dañarlo.", "muted", "small")),
                Ui.section("Rendimiento", Ui.label("Hasta " + Ui.memory(profile.memoryMb()) + " de memoria"),
                        Ui.row(Ui.button("Memoria y gráficos", () -> window.show(MainWindow.Page.PERFORMANCE)))),
                Ui.section("Ventana", resolution),
                Ui.section("Archivos", Ui.row(Ui.button("Abrir carpeta",
                        () -> window.openFolder(window.services.paths.profile(profile.id()))), delete)),
                Ui.section("", Ui.row(save)));
        editor.disableProperty().bind(window.game.busy);
        HBox.setHgrow(editor, Priority.ALWAYS);
        return editor;
    }

    private void delete(Profile profile) {
        if (!window.confirm("¿Eliminar «" + profile.name() + "»?", "Se borrarán para siempre sus mundos, mods, "
                + "capturas y opciones. Los demás perfiles no cambian.", "Eliminar perfil")) {
            return;
        }
        window.run(() -> profiles.delete(profile.id()), report -> {
            if (!report.complete()) {
                window.message(Alert.AlertType.WARNING, "No se pudo eliminar todo", describe(report));
            }
            window.refresh(MainWindow.Page.PROFILES);
        }, e -> window.error("No se pudo eliminar el perfil", e));
    }

    static String describe(DataCleaner.Report report) {
        return "Estos archivos están en uso. Cierra el programa que los utiliza y vuelve a intentarlo:\n\n"
                + report.failures().stream().limit(8).map(f -> f.path().toString()).collect(Collectors.joining("\n"));
    }

    private void save(String error, MainWindow.Work<?> work) {
        if (window.attempt(error, work)) {
            window.show(MainWindow.Page.PROFILES);
        }
    }

}
