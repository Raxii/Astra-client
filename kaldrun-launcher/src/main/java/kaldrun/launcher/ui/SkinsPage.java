package kaldrun.launcher.ui;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import kaldrun.launcher.skin.SkinImage;
import kaldrun.launcher.skin.SkinStore;
import kaldrun.launcher.skin.SkinStore.Design;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** Biblioteca de diseños de skin. */
final class SkinsPage {

    private static final String ALL = "Todas";
    private static final String FAVOURITES = "Favoritas";

    private final MainWindow window;
    private final SkinStore store;
    private final FlowPane tiles = new FlowPane(Ui.M, Ui.M);
    private final ComboBox<String> filter = new ComboBox<>();

    SkinsPage(MainWindow window) {
        this.window = window;
        this.store = window.skins;
    }

    Region view() {
        filter.getItems().addAll(ALL, FAVOURITES);
        filter.getItems().addAll(store.collections());
        filter.setValue(ALL);
        filter.setOnAction(e -> fill());
        fill();
        return Ui.page("Skins", "Diseña, importa y exporta tus skins sin conexión.",
                window.minecraftSkin.view(),
                Ui.row(Ui.button("Nueva Classic", () -> create(false), "primary"), Ui.button("Nueva Slim", () -> create(true)),
                        Ui.button("Importar PNG…", this::importSkin), Ui.spacer(), filter), tiles,
                Ui.paragraph("Tus diseños se guardan sólo en este equipo. Para usar uno en Minecraft, expórtalo y súbelo en minecraft.net.", "muted", "small"));
    }

    private void fill() {
        tiles.getChildren().clear();
        List<Design> shown = store.all().stream().filter(d -> switch (filter.getValue()) {
            case ALL -> true;
            case FAVOURITES -> d.favourite();
            default -> d.collection().equals(filter.getValue());
        }).toList();
        for (Design design : shown) {
            window.attemptQuietly(() -> tiles.getChildren().add(tile(design, store.image(design))));
        }
        if (shown.isEmpty()) {
            tiles.getChildren().add(Ui.label(store.all().isEmpty() ? "Todavía no hay ninguna. Empieza una nueva o importa un PNG."
                    : "No hay ninguna aquí.", "muted"));
        }
    }

    private Node tile(Design design, SkinImage image) {
        ImageView picture = new ImageView(SkinView.flat(image, design.slim(), 5));
        Button open = new Button(null, picture);
        open.getStyleClass().add("skin-picture");
        open.setAccessibleText("Editar " + design.name());
        open.setOnAction(e -> window.openStudio(design));
        Label name = Ui.label(design.name(), "strong");
        Label details = Ui.label((design.slim() ? "Slim" : "Classic") + (design.collection().isEmpty() ? "" : "   ·   " + design.collection()), "muted", "small");
        name.setMaxWidth(212);
        details.setMaxWidth(212);
        Button star = Ui.button(design.favourite() ? "★" : "☆", () -> change("No se pudo guardar", () ->
                store.replace(design.with(design.name(), design.collection(), !design.favourite()))), "link");
        star.setAccessibleText(design.favourite() ? "Quitar de favoritas" : "Añadir a favoritas");
        return new VBox(Ui.XS, open, name, details, Ui.row(star,
                Ui.button("Duplicar", () -> change("No se pudo duplicar", () -> store.duplicate(design)), "link"),
                Ui.button("Eliminar", () -> delete(design), "link")));
    }

    private void change(String problem, MainWindow.Work<?> work) {
        if (window.attempt(problem, work)) {
            window.show(MainWindow.Page.SKINS);
        }
    }

    private void delete(Design design) {
        if (window.confirm("¿Eliminar «" + design.name() + "»?", "Se borran el dibujo y sus versiones anteriores. No se puede deshacer.", "Eliminar")) {
            change("No se pudo eliminar", () -> {
                store.delete(design);
                return null;
            });
        }
    }

    private void create(boolean slim) {
        window.attempt("No se pudo crear la skin", () -> {
            window.openStudio(store.create("Nueva skin", slim, "", SkinImage.template(slim)));
            return null;
        });
    }

    private void importSkin() {
        window.attempt("No se pudo importar la skin", () -> {
            Optional<Picked> picked = choose(window);
            if (picked.isPresent()) {
                store.create(picked.get().name(), picked.get().slim(), "", picked.get().image());
                window.show(MainWindow.Page.SKINS);
            }
            return null;
        });
    }

    record Picked(String name, SkinImage image, boolean slim) {
    }

    static Optional<Picked> choose(MainWindow window) throws IOException {
        File file = chooser("Elige una skin").showOpenDialog(window.root().getScene().getWindow());
        return file == null ? Optional.empty() : Optional.of(read(file.toPath()));
    }

    /** Distingue el modelo por la columna que sólo usan los brazos Classic. */
    static Picked read(Path file) throws IOException {
        SkinImage image = SkinImage.read(file);
        boolean slim = true;
        for (int y = 20; y < 32; y++) {
            slim &= image.get(54, y) >>> 24 == 0;
        }
        String name = file.getFileName().toString().replaceFirst("(?i)\\.png$", "").strip();
        return new Picked(name.isEmpty() ? "Importada" : name.substring(0, Math.min(name.length(), 40)), image, slim);
    }

    static Optional<Path> chooseExport(MainWindow window, String name) {
        FileChooser chooser = chooser("Exportar skin");
        chooser.setInitialFileName(name.replaceAll("[\\\\/:*?\"<>|]", "_") + ".png");
        return Optional.ofNullable(chooser.showSaveDialog(window.root().getScene().getWindow())).map(File::toPath);
    }

    private static FileChooser chooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imagen PNG", "*.png"));
        return chooser;
    }
}
