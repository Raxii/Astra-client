package kaldrun.launcher.ui;

import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import kaldrun.launcher.game.GameVersion;

/** Las versiones más jugadas a la vista y todas las demás en una tabla con buscador y filtro. */
final class VersionsPage {

    private static final int COLUMNS = 5;
    private static final double ROW_HEIGHT = 44;

    private enum Filter {
        ALL("Todas"), KALDRUN("Con AZKERON"), FABRIC("Con Fabric"), VANILLA("Sin mods");

        final String title;

        Filter(String title) {
            this.title = title;
        }

        boolean accepts(GameVersion v) {
            return switch (this) {
                case ALL -> true;
                case KALDRUN -> v.kaldrun();
                case FABRIC -> v.fabric();
                case VANILLA -> !v.fabric();
            };
        }
    }

    private final MainWindow window;
    private final String selected;
    private final FilteredList<GameVersion> filtered;
    private final TextField search = new TextField();
    private Filter filter = Filter.ALL;

    VersionsPage(MainWindow window) {
        this.window = window;
        this.selected = window.services.profiles.selected().minecraftVersion();
        this.filtered = new FilteredList<>(FXCollections.observableArrayList(window.services.catalog.all()));
    }

    Region view() {
        search.setPromptText("Buscar, por ejemplo 1.16.5");
        search.setPrefColumnCount(18);
        search.textProperty().addListener((o, before, text) -> applyFilter());
        HBox tools = Ui.row(search, Ui.spacer(), Ui.segmented(Filter.values(), filter, f -> f.title, null, f -> {
            filter = f;
            applyFilter();
        }));

        ListView<GameVersion> list = new ListView<>(filtered);
        list.setPlaceholder(Ui.label("Ninguna versión coincide con la búsqueda.", "muted"));
        list.setCellFactory(v -> new VersionCell());
        list.disableProperty().bind(window.game.busy);
        list.setFixedCellSize(ROW_HEIGHT);
        list.setMinHeight(5 * ROW_HEIGHT);
        list.setOnKeyPressed(e -> {
            GameVersion chosen = list.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && chosen != null) {
                use(chosen);
            }
        });
        VBox all = new VBox(Ui.S, tools, list);
        VBox.setVgrow(list, Priority.ALWAYS);
        VBox.setVgrow(all, Priority.ALWAYS);
        return Ui.page("Versiones", "Cada versión usa su propio perfil, así tus mundos no se mezclan.",
                new VBox(Ui.S, Ui.label("Más jugadas", "section"), featured()), all);
    }

    private Node featured() {
        GridPane grid = new GridPane(Ui.S, Ui.S);
        for (int i = 0; i < COLUMNS; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / COLUMNS);
            grid.getColumnConstraints().add(column);
        }
        int index = 0;
        for (GameVersion version : window.services.catalog.featured()) {
            Button tile = Ui.button("", () -> use(version), "tile");
            Label contents = Ui.label(contents(version), "small", version.kaldrun() ? "accent" : "muted");
            tile.setGraphic(new VBox(Ui.label(version.id(), "tile-title"), contents));
            tile.setAccessibleText("Minecraft " + version.id() + ", " + contents(version));
            tile.setMaxWidth(Double.MAX_VALUE);
            tile.disableProperty().bind(window.game.busy);
            if (version.id().equals(selected)) {
                tile.getStyleClass().add("selected");
            }
            grid.add(tile, index % COLUMNS, index / COLUMNS);
            index++;
        }
        return grid;
    }

    /** Qué se instala con esa versión. */
    static String contents(GameVersion version) {
        return version.kaldrun() ? "AZKERON y Fabric" : version.fabric() ? "Fabric" : "Sin mods";
    }

    private void applyFilter() {
        String text = search.getText().strip();
        filtered.setPredicate(v -> v.id().contains(text) && filter.accepts(v));
    }

    private void use(GameVersion version) {
        if (window.attempt("No se pudo elegir la versión", () -> window.services.profiles.useVersion(version))) {
            window.show(MainWindow.Page.HOME);
        }
    }

    private final class VersionCell extends ListCell<GameVersion> {
        @Override
        protected void updateItem(GameVersion version, boolean empty) {
            super.updateItem(version, empty);
            setText(null);
            if (empty || version == null) {
                setGraphic(null);
                return;
            }
            Label id = column(version.id(), 110, "strong");
            Label contents = column(contents(version), 170, version.kaldrun() ? "accent" : "muted");
            Node action = version.id().equals(selected) ? Ui.label("En uso", "muted")
                    : Ui.button("Usar", () -> use(version), "quiet");
            setGraphic(Ui.row(id, contents, column(version.released(), 110, "mono", "muted"), Ui.spacer(), action));
        }

        private static Label column(String text, double width, String... styles) {
            Label label = Ui.label(text, styles);
            label.setMinWidth(width);
            return label;
        }
    }
}
