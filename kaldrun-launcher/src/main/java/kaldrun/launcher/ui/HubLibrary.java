package kaldrun.launcher.ui;

import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import kaldrun.launcher.content.ContentLibrary;
import kaldrun.launcher.content.ContentLibrary.Entry;
import kaldrun.launcher.content.ContentLibrary.Item;
import kaldrun.launcher.content.ContentLibrary.RestorePoint;
import kaldrun.launcher.content.ContentLibrary.Update;
import kaldrun.launcher.content.ContentType;
import kaldrun.launcher.content.PackInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lo instalado en el perfil activo. Funciona sin conexión. */
final class HubLibrary {

    private final HubPage hub;
    private final MainWindow window;
    private final ContentLibrary content;

    HubLibrary(HubPage hub) {
        this.hub = hub;
        this.window = hub.window;
        this.content = window.services.content;
    }

    private record Loaded(Map<ContentType, List<Entry>> entries, List<String> order, Map<Entry, PackInfo> packs,
                          Item pack, List<RestorePoint> points) {
    }

    Region view() {
        VBox view = new VBox(Ui.label("Leyendo el perfil…", "muted"));
        if (hub.version == null) {
            view.getChildren().setAll(Ui.paragraph(hub.unavailable(ContentType.MOD), "muted"));
            return view;
        }
        window.run(this::load, loaded -> fill(view, loaded), e -> {
            view.getChildren().setAll(Ui.paragraph("No se pudo leer el perfil.", "muted"));
            window.error("No se pudo leer el contenido del perfil", e);
        });
        return view;
    }

    private Loaded load() throws Exception {
        Map<ContentType, List<Entry>> entries = new LinkedHashMap<>();
        for (ContentType type : List.of(ContentType.MOD, ContentType.RESOURCE_PACK, ContentType.SHADER)) {
            entries.put(type, content.entries(hub.profile, hub.version, type));
        }
        List<String> order = content.activePacks(hub.profile);
        Map<Entry, PackInfo> packs = new LinkedHashMap<>();
        for (Entry entry : entries.get(ContentType.RESOURCE_PACK)) {
            try {
                packs.put(entry, PackInfo.read(entry.file()));
            } catch (java.io.IOException e) {
                // Uno dañado se muestra igualmente, para poder eliminarlo.
            }
        }
        // Arriba el que tapa a los demás, como en el menú de Minecraft.
        entries.get(ContentType.RESOURCE_PACK).sort(Comparator.comparingInt(
                (Entry e) -> order.indexOf(e.file().getFileName().toString())).reversed());
        return new Loaded(entries, order, packs, content.pack(hub.profile).orElse(null), content.restorePoints(hub.profile));
    }

    private void fill(VBox view, Loaded loaded) {
        VBox updates = new VBox(Ui.S);
        view.getChildren().setAll(Ui.row(Ui.button("Buscar actualizaciones", () -> findUpdates(updates)), Ui.spacer(),
                Ui.button("Abrir carpeta", () -> window.openFolder(window.services.paths.profile(hub.profile.id())), "quiet")), updates);
        VBox.setMargin(updates, new javafx.geometry.Insets(Ui.M, 0, Ui.M, 0));
        if (loaded.pack() != null) {
            view.getChildren().add(Ui.section("Modpack", Ui.label(loaded.pack().title() + " " + loaded.pack().version(), "strong"),
                    Ui.paragraph("Este perfil lo creó un modpack. Para quitarlo, elimina el perfil.", "muted", "small")));
        }
        section(view, loaded, ContentType.MOD, "Mods", "Las optimizaciones se administran en la pestaña Rendimiento.");
        section(view, loaded, ContentType.RESOURCE_PACK, "Texturas", "El de más arriba tapa a los de abajo.");
        section(view, loaded, ContentType.SHADER, "Shaders", "Sólo puede haber uno activo.");
        if (!loaded.points().isEmpty()) {
            VBox points = new VBox();
            for (RestorePoint point : loaded.points()) {
                points.getChildren().add(contentRow(new VBox(Ui.label(point.label()),
                        Ui.label(HubCatalog.date(point.date()), "muted", "small")), Ui.button("Volver aquí", () -> restore(point), "quiet")));
            }
            view.getChildren().add(Ui.section("Puntos de restauración", points, Ui.paragraph("Se guardan los cinco últimos. "
                    + "Sólo cambian mods, texturas y shaders: los mundos no se tocan.", "muted", "small")));
        }
        view.disableProperty().bind(window.game.busy);
    }

    private void section(VBox view, Loaded loaded, ContentType type, String title, String note) {
        String reason = hub.unavailable(type);
        if (reason != null) {
            return;
        }
        VBox rows = new VBox();
        loaded.entries().get(type).forEach(e -> rows.getChildren().add(row(loaded, e)));
        if (rows.getChildren().isEmpty()) {
            rows.getChildren().add(Ui.label("Todavía no hay ninguno.", "muted"));
        }
        view.getChildren().add(Ui.section(title, rows, Ui.row(Ui.button("Añadir archivo…", () -> importFile(type)),
                Ui.button("Buscar en el Hub", () -> hub.open(HubPage.Tab.of(type)), "quiet")), Ui.paragraph(note, "muted", "small")));
    }

    private Node row(Loaded loaded, Entry entry) {
        Item item = entry.item();
        CheckBox active = new CheckBox();
        active.setSelected(entry.enabled());
        active.setAccessibleText("Usar " + entry.name());
        active.setOnAction(e -> change("No se pudo cambiar " + entry.name(),
                () -> content.setEnabled(hub.profile, hub.version, entry, active.isSelected())));
        PackInfo info = loaded.packs().get(entry);
        String facts = item == null ? "Añadido a mano" : item.version() + "   ·   de " + item.author() + "   ·   "
                + Ui.size(item.size()) + "   ·   " + item.license() + (item.automatic() ? "   ·   Lo necesita otro mod" : "");
        if (info != null) {
            facts += (info.resolution() == 0 ? "" : "   ·   " + info.resolution() + "x") + "   ·   formato " + info.format();
        }
        Label name = Ui.label(entry.name(), "strong");
        VBox text = new VBox(2, name, Ui.label(facts, "muted", "small"));
        text.setMinWidth(0);
        HBox row = contentRow(active, text);
        if (info != null && info.icon() != null) {
            row.getChildren().add(1, picture(info.icon()));
        }
        if (entry.type() == ContentType.RESOURCE_PACK && entry.enabled() && loaded.order().size() > 1) {
            row.getChildren().addAll(Ui.button("Subir", () -> move(loaded, entry, 1), "quiet"),
                    Ui.button("Bajar", () -> move(loaded, entry, -1), "quiet"));
        }
        if (entry.type() == ContentType.SHADER) {
            row.getChildren().add(Ui.button("Restaurar ajustes", () -> change("No se pudieron restaurar los ajustes",
                    () -> content.resetShader(entry)), "quiet"));
        }
        if (item != null) {
            row.getChildren().add(Ui.button("Ver proyecto", () -> window.host.showDocument(item.page()), "quiet"));
        }
        row.getChildren().add(Ui.button("Eliminar", () -> remove(entry), "quiet", "danger"));
        return row;
    }

    private static Node picture(byte[] content) {
        ImageView view = new ImageView();
        view.setFitWidth(36);
        view.setFitHeight(36);
        view.setPreserveRatio(true);
        try {
            WritableImage image = RemoteImages.decode(content, 72, 72);
            view.setImage(image);
        } catch (java.io.IOException e) {
            // Sin imagen: el nombre basta.
        }
        return view;
    }

    private static HBox contentRow(Node... children) {
        HBox row = Ui.row(children);
        row.setSpacing(Ui.M);
        row.getStyleClass().add("content-row");
        for (Node child : children) {
            if (child instanceof VBox) {
                HBox.setHgrow(child, Priority.ALWAYS);
            }
        }
        return row;
    }

    private interface Change {
        void run() throws Exception;
    }

    private void change(String error, Change change) {
        window.attempt(error, () -> {
            change.run();
            return null;
        });
        window.refresh(MainWindow.Page.HUB);
    }

    private void move(Loaded loaded, Entry entry, int step) {
        List<String> order = new ArrayList<>(loaded.order());
        int from = order.indexOf(entry.file().getFileName().toString());
        int to = from + step;
        if (to >= 0 && to < order.size()) {
            Collections.swap(order, from, to);
            change("No se pudo cambiar el orden", () -> content.setActivePacks(hub.profile, hub.version, order));
        }
    }

    private void remove(Entry entry) {
        if (!window.confirm("¿Eliminar " + entry.name() + "?", "Se quita de este perfil. Podrás recuperarlo desde los puntos "
                + "de restauración.", "Eliminar")) {
            return;
        }
        window.run(() -> content.remove(hub.profile, hub.version, entry), orphans -> {
            hub.offerOrphans(orphans);
            window.refresh(MainWindow.Page.HUB);
        }, e -> window.error("No se pudo eliminar " + entry.name(), e));
    }

    private void restore(RestorePoint point) {
        if (window.confirm("¿Volver a este punto?", "Mods, texturas y shaders quedarán como estaban el "
                + HubCatalog.date(point.date()) + ". Los cambios posteriores se pierden.", "Volver")) {
            change("No se pudo restaurar", () -> content.restore(hub.profile, hub.version, point));
        }
    }

    private void importFile(ContentType type) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Elige un archivo " + type.extension);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivos " + type.extension, "*" + type.extension));
        File file = chooser.showOpenDialog(window.root().getScene().getWindow());
        if (file != null) {
            change("No se pudo añadir el archivo", () -> content.importFile(hub.profile, hub.version, type, file.toPath()));
        }
    }

    // --- Actualizaciones

    private void findUpdates(VBox target) {
        target.getChildren().setAll(Ui.label("Consultando Modrinth…", "muted"));
        window.run(() -> {
            List<Update> found = new ArrayList<>(content.updates(hub.profile, hub.version));
            content.packUpdate(hub.profile, hub.version).ifPresent(found::addFirst);
            return found;
        }, updates -> showUpdates(target, updates), e -> target.getChildren().setAll(
                Ui.paragraph("No se pueden consultar las actualizaciones ahora. " + e.getMessage(), "muted")));
    }

    private void showUpdates(VBox target, List<Update> updates) {
        target.getChildren().clear();
        if (updates.isEmpty()) {
            target.getChildren().add(Ui.label("Todo está al día.", "muted"));
            return;
        }
        List<Update> plain = updates.stream().filter(u -> u.item().type() != ContentType.MODPACK).toList();
        for (Update update : updates) {
            String facts = update.item().version() + " → " + update.next().number() + "   ·   "
                    + HubCatalog.date(update.next().published()) + "   ·   " + Ui.size(update.next().size());
            target.getChildren().add(contentRow(new VBox(2, Ui.label(update.item().title(), "strong"), Ui.label(facts, "muted", "small")),
                    Ui.button("Ver cambios", () -> showChanges(update), "quiet"),
                    Ui.button("Actualizar", () -> update(List.of(update)))));
        }
        if (plain.size() > 1) {
            target.getChildren().add(Ui.row(Ui.button("Actualizar todo", () -> update(plain), "primary")));
        }
    }

    private void showChanges(Update update) {
        window.run(() -> window.services.modrinth.changelog(update.next().id()), text -> hub.message(
                update.item().title() + " " + update.next().number(), text.isBlank() ? "El autor no ha descrito los cambios."
                        : text.length() > 1500 ? text.substring(0, 1500) + "…" : text),
                e -> window.error("No se pudieron consultar los cambios", e));
    }

    private void update(List<Update> updates) {
        Update first = updates.getFirst();
        if (first.item().type() == ContentType.MODPACK) {
            window.run(() -> content.updatePack(hub.profile, hub.version, first),
                    work -> window.services.downloads.add(first.item().title(), work),
                    e -> window.error("No se puede actualizar " + first.item().title(), e));
        } else {
            window.run(() -> content.planUpdates(hub.profile, hub.version, updates), plan -> hub.confirm(plan, first.item().type()),
                    e -> window.error("No se puede actualizar", e));
        }
    }
}
