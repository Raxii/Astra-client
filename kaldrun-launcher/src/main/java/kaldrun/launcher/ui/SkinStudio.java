package kaldrun.launcher.ui;

import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import kaldrun.launcher.skin.SkinEditor;
import kaldrun.launcher.skin.SkinEditor.Tool;
import kaldrun.launcher.skin.SkinImage;
import kaldrun.launcher.skin.SkinStore;
import kaldrun.launcher.skin.SkinStore.Design;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/** Editor de un diseño. Sigue abierto al cambiar de página, y guarda solo al volver a la biblioteca o cerrar. */
final class SkinStudio {

    /** Tonos de piel, pelo, ropa y los neutros. */
    private static final int[] PALETTE = {
            0xF3CFB3, 0xE0AC8A, 0xC99B7C, 0xA06A48, 0x7A4A2E, 0x4B2C1C, 0x2B1B14, 0x000000,
            0xFFFFFF, 0xC9CBD4, 0x8A8E9C, 0x555A68, 0x363B52, 0x24222E, 0xF2D479, 0xD88B2F,
            0xC4473A, 0x8C2636, 0xD96C9F, 0x8E5BC0, 0x5B4FB8, 0x3E6FC4, 0x3FA7B5, 0x4C9A5B};

    private final MainWindow window;
    private final SkinStore store;
    private final SkinEditor editor;
    private final SkinView view = new SkinView();
    private final SkinCanvas canvas;
    private final Label status = Ui.label("", "muted", "small");
    private final Region swatch = new Region();
    private final TextField hex = new TextField();
    private final Slider hue = new Slider(0, 360, 0);
    private final Slider saturation = new Slider(0, 100, 0);
    private final Slider brightness = new Slider(0, 100, 0);
    private final Button undo;
    private final Button redo;
    private final Button save = Ui.button("Guardar", this::save, "primary");
    private Design design;
    private SkinImage lastSaved;
    private boolean updatingColor;

    SkinStudio(MainWindow window, Design design, SkinImage image) {
        this.window = window;
        this.store = window.skins;
        this.design = design;
        this.lastSaved = image;
        this.editor = new SkinEditor(image, design.slim());
        this.canvas = new SkinCanvas(editor, this::changed, status::setText);
        this.undo = Ui.button("Deshacer", () -> step(editor::undo));
        this.redo = Ui.button("Rehacer", () -> step(editor::redo));
        undo.setTooltip(new Tooltip("Ctrl+Z"));
        redo.setTooltip(new Tooltip("Ctrl+Y"));
        swatch.getStyleClass().add("swatch");
        swatch.setMinSize(32, 32);
        swatch.setMaxSize(32, 32);
        hex.setPrefColumnCount(8);
        hex.setAccessibleText("Color en hexadecimal");
        hex.setOnAction(e -> {
            String text = hex.getText().strip().replaceFirst("^#", "");
            if (text.matches("[0-9a-fA-F]{6}")) {
                editor.setColor(Integer.parseInt(text, 16));
            }
            showColor();
        });
        for (Slider slider : List.of(hue, saturation, brightness)) {
            slider.valueProperty().addListener((o, before, after) -> {
                if (!updatingColor) {
                    Color c = Color.hsb(hue.getValue(), saturation.getValue() / 100, brightness.getValue() / 100);
                    editor.setColor((int) Math.round(c.getRed() * 255) << 16 | (int) Math.round(c.getGreen() * 255) << 8 | (int) Math.round(c.getBlue() * 255));
                    showSwatch();
                }
            });
        }
        view.setModel(design.slim());
        view.onPaint(editor::begin, (x, y) -> {
            editor.apply(x, y);
            changed();
        }, () -> {
            editor.end();
            changed();
        });
        showColor();
        changed();
    }

    private void step(Runnable action) {
        action.run();
        changed();
    }

    private void changed() {
        if (editor.tool() == Tool.PICKER) {
            showColor();
        }
        canvas.draw();
        view.setImage(editor.image());
        undo.setDisable(!editor.canUndo());
        redo.setDisable(!editor.canRedo());
        save.setText(isDirty() ? "Guardar" : "Guardado");
        save.setDisable(!isDirty());
    }

    private boolean isDirty() {
        return !editor.image().equals(lastSaved) || editor.slim() != design.slim();
    }

    /** @return falso si no se pudo guardar */
    boolean save() {
        return !isDirty() || window.attempt("No se pudo guardar la skin", () -> {
            design = store.save(design, editor.image(), editor.slim());
            lastSaved = editor.image().copy();
            changed();
            return null;
        });
    }

    private void showColor() {
        int rgb = editor.color() & 0xFFFFFF;
        Color c = Color.rgb(rgb >> 16, rgb >> 8 & 255, rgb & 255);
        updatingColor = true;
        hue.setValue(c.getHue());
        saturation.setValue(c.getSaturation() * 100);
        brightness.setValue(c.getBrightness() * 100);
        updatingColor = false;
        showSwatch();
    }

    private void showSwatch() {
        String text = "%06X".formatted(editor.color() & 0xFFFFFF);
        swatch.setStyle("-fx-background-color: #" + text + ";");
        hex.setText("#" + text);
    }

    Region page() {
        VBox content = new VBox(Ui.M, header(), new HBox(Ui.M, tools(), drawing(), preview()));
        Region page = Ui.page(design.name(), "Se guarda sólo en este equipo. Arrastra sobre el fondo de la vista 3D para girarla.", content);
        page.addEventFilter(KeyEvent.KEY_PRESSED, this::shortcut);
        return page;
    }

    private void shortcut(KeyEvent event) {
        if (event.getTarget() instanceof TextField) {
            return;
        }
        if (event.isShortcutDown()) {
            switch (event.getCode()) {
                case Z -> step(event.isShiftDown() ? editor::redo : editor::undo);
                case Y -> step(editor::redo);
                case S -> save();
                default -> {
                    return;
                }
            }
            event.consume();
        }
    }

    private Node header() {
        Button export = Ui.button("Exportar…", this::export);
        return Ui.row(Ui.button("Volver", window::closeStudio), undo, redo, Ui.spacer(), export, save);
    }

    private void export() {
        SkinsPage.chooseExport(window, design.name()).ifPresent(file -> {
            if (window.attempt("No se pudo exportar la skin", () -> {
                editor.image().write(file);
                return null;
            })) {
                window.hubNotice("Guardada en " + file.getFileName());
            }
        });
    }

    private Node tools() {
        Node tool = Ui.segmented(Tool.values(), editor.tool(), t -> switch (t) {
            case PENCIL -> "Lápiz";
            case ERASER -> "Borrador";
            case FILL -> "Cubo";
            case PICKER -> "Cuentagotas";
        }, t -> switch (t) {
            case PENCIL -> Icon.PENCIL;
            case ERASER -> Icon.ERASER;
            case FILL -> Icon.FILL;
            case PICKER -> Icon.PICKER;
        }, t -> {
            editor.setTool(t);
            canvas.draw();
        });
        Node brush = Ui.segmented(new Integer[] {1, 2, 3, 4}, editor.brush(), String::valueOf, null, editor::setBrush);
        FlowPane palette = new FlowPane(Orientation.HORIZONTAL, Ui.XS, Ui.XS);
        palette.setPrefWrapLength(8 * 24);
        for (int rgb : PALETTE) {
            Button color = new Button();
            color.getStyleClass().add("palette-color");
            color.setStyle("-fx-background-color: #%06X;".formatted(rgb));
            color.setAccessibleText("Color #%06X".formatted(rgb));
            color.setOnAction(e -> {
                editor.setColor(rgb);
                showColor();
            });
            palette.getChildren().add(color);
        }
        GridPane sliders = new GridPane();
        sliders.setHgap(Ui.S);
        sliders.setVgap(Ui.S);
        ColumnConstraints names = new ColumnConstraints();
        names.setMinWidth(Region.USE_PREF_SIZE);
        sliders.getColumnConstraints().add(names);
        sliders.addRow(0, Ui.label("Tono", "muted", "small"), hue);
        sliders.addRow(1, Ui.label("Saturación", "muted", "small"), saturation);
        sliders.addRow(2, Ui.label("Brillo", "muted", "small"), brightness);
        VBox tools = new VBox(Ui.M, tool, new VBox(Ui.XS, Ui.label("Tamaño", "muted", "small"), brush), palette,
                Ui.row(swatch, hex), sliders, Ui.paragraph("El borrador sólo actúa en la capa exterior: Minecraft no admite "
                + "transparencia en la interior.", "muted", "small"));
        tools.setMinWidth(208);
        tools.setMaxWidth(208);
        return tools;
    }

    private Node drawing() {
        ScrollPane scroll = new ScrollPane(canvas);
        scroll.getStyleClass().add("drawing");
        scroll.setPrefViewportWidth(SkinImage.SIZE * 8);
        scroll.setPrefViewportHeight(SkinImage.SIZE * 7);
        scroll.setMinWidth(200);
        canvas.setOnScroll(e -> {
            if (e.isShortcutDown()) {
                canvas.setZoom(canvas.zoom() + (e.getDeltaY() > 0 ? 1 : -1));
                e.consume();
            }
        });
        HBox zoom = Ui.row(Ui.button("−", () -> canvas.setZoom(canvas.zoom() - 2)), Ui.button("+", () -> canvas.setZoom(canvas.zoom() + 2)),
                status);
        VBox box = new VBox(Ui.S, scroll, zoom);
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(SkinImage.SIZE * 8 + 20);
        return box;
    }

    private Node preview() {
        CheckBox layer = new CheckBox("Capa exterior");
        layer.setSelected(true);
        layer.setOnAction(e -> view.showOuterLayer(layer.isSelected()));
        Node model = Ui.segmented(new Boolean[] {false, true}, editor.slim(), s -> s ? "Slim" : "Classic", null, slim -> {
            editor.setSlim(slim);
            view.setModel(slim);
            changed();
        });
        HBox turn = Ui.row(Ui.button("Girar", () -> view.turn(90)), layer);
        VBox box = new VBox(Ui.S, view, model, turn, details());
        box.setMinWidth(230);
        box.setPrefWidth(280);
        VBox.setVgrow(view, Priority.ALWAYS);
        return box;
    }

    private Node details() {
        TextField name = new TextField(design.name());
        name.setAccessibleText("Nombre");
        ComboBox<String> collection = new ComboBox<>();
        collection.setEditable(true);
        collection.setPromptText("Sin colección");
        collection.getItems().setAll(store.collections());
        collection.setValue(design.collection());
        collection.setMaxWidth(Double.MAX_VALUE);
        Button apply = Ui.button("Aplicar", () -> {
            if (save() && window.attempt("No se pudo cambiar el nombre", () -> {
                String chosen = collection.getEditor().getText();
                design = store.replace(design.with(name.getText(), chosen == null ? "" : chosen, design.favourite()));
                return null;
            })) {
                window.show(MainWindow.Page.SKINS);
            }
        });
        ComboBox<Path> history = new ComboBox<>();
        window.attemptQuietly(() -> history.getItems().setAll(store.versions(design)));
        history.setPromptText(history.getItems().isEmpty() ? "Sin versiones anteriores" : "Versiones anteriores");
        history.setDisable(history.getItems().isEmpty());
        history.setMaxWidth(Double.MAX_VALUE);
        history.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Path file) {
                return file == null ? "" : HubCatalog.moment(Instant.ofEpochMilli(
                        Long.parseLong(file.getFileName().toString().replace(".png", ""))));
            }

            @Override
            public Path fromString(String text) {
                throw new UnsupportedOperationException();
            }
        });
        history.setOnAction(e -> {
            if (history.getValue() != null) {
                window.attempt("No se pudo abrir esa versión", () -> {
                    editor.replace(SkinImage.read(history.getValue()));
                    changed();
                    return null;
                });
            }
        });
        return new VBox(Ui.S, Ui.label("Nombre y colección", "muted", "small"), name, collection, apply, history);
    }
}
