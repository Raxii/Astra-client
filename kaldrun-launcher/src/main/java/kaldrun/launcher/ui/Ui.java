package kaldrun.launcher.ui;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;
import java.util.function.Function;

/** Componentes del sistema de diseño. Los espaciados son múltiplos de 4. */
final class Ui {

    static final double XS = 4;
    static final double S = 8;
    static final double M = 16;
    static final double L = 24;
    static final double XL = 40;

    private static final double SECTION_TITLE_WIDTH = 190;

    private Ui() {
    }

    /** Texto de una línea. */
    static Label label(String text, String... styles) {
        Label label = new Label(text);
        label.getStyleClass().addAll(styles);
        return label;
    }

    /** Frase que puede ocupar varias líneas. */
    static Label paragraph(String text, String... styles) {
        Label label = label(text, styles);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE); // evita que JavaFX recorte las líneas
        return label;
    }

    static Button button(String text, Runnable action, String... styles) {
        Button button = new Button(text);
        button.getStyleClass().addAll(styles);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(e -> action.run());
        return button;
    }

    static HBox row(Node... children) {
        HBox row = new HBox(S, children);
        row.getStyleClass().add("row");
        return row;
    }

    static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        VBox.setVgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    static VBox page(String title, String subtitle, Node... children) {
        VBox page = new VBox(L, new VBox(XS, label(title, "title"), paragraph(subtitle, "muted")));
        page.getStyleClass().add("page");
        page.getChildren().addAll(children);
        return page;
    }

    /** Bloque de ajustes: título a la izquierda y controles a la derecha, separado por una línea. */
    static HBox section(String title, Node... children) {
        Label heading = label(title, "section");
        heading.setMinWidth(SECTION_TITLE_WIDTH);
        heading.setMaxWidth(SECTION_TITLE_WIDTH);
        VBox content = new VBox(S, children);
        HBox.setHgrow(content, Priority.ALWAYS);
        HBox section = new HBox(M, heading, content);
        section.getStyleClass().add("ruled");
        return section;
    }

    /** Selector de una opción entre varias. El nombre de cada opción se muestra o queda como ayuda del icono. */
    static <T> HBox segmented(T[] options, T current, Function<T, String> name, Function<T, Icon> icon,
                              Consumer<T> chosen) {
        ToggleGroup group = new ToggleGroup();
        HBox box = new HBox();
        box.getStyleClass().add("segmented");
        for (T option : options) {
            ToggleButton button = new ToggleButton();
            if (icon == null) {
                button.setText(name.apply(option));
            } else {
                button.setGraphic(icon.apply(option).node());
                button.setTooltip(new Tooltip(name.apply(option)));
                button.setAccessibleText(name.apply(option));
            }
            button.setMinWidth(Region.USE_PREF_SIZE);
            button.setToggleGroup(group);
            button.setSelected(option.equals(current));
            button.setOnAction(e -> {
                button.setSelected(true); // siempre hay una opción elegida
                chosen.accept(option);
            });
            box.getChildren().add(button);
        }
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    static String size(long bytes) {
        return bytes < 1_000_000 ? Math.max(1, bytes / 1000) + " KB" : bytes < 1_000_000_000 ? "%d MB".formatted(bytes / 1_000_000)
                : "%.1f GB".formatted(bytes / 1_000_000_000.0);
    }

    static String memory(int megabytes) {
        return "%.1f GB".formatted(megabytes / 1024.0);
    }
}
