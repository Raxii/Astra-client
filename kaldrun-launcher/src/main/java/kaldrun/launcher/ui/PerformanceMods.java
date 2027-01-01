package kaldrun.launcher.ui;

import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.performance.ModSet;
import kaldrun.launcher.performance.PerformanceEngine;
import kaldrun.launcher.performance.PerformanceMod;
import kaldrun.launcher.performance.PerformanceState;
import kaldrun.launcher.profile.Profile;

import java.util.Optional;

/** Mods de optimización del perfil: qué hace cada uno, su versión y su licencia. */
final class PerformanceMods {

    private final MainWindow window;
    private final Profile profile;
    private final GameVersion version;
    private final PerformanceEngine engine;
    private final VBox view = new VBox(Ui.M);
    private final VBox updates = new VBox(Ui.S);

    PerformanceMods(MainWindow window, Profile profile, GameVersion version) {
        this.window = window;
        this.profile = profile;
        this.version = version;
        this.engine = window.services.performance;
    }

    Region view() {
        fill();
        return view;
    }

    private void fill() {
        view.getChildren().clear();
        if (version == null || !version.fabric()) {
            view.getChildren().add(Ui.paragraph("Estas optimizaciones necesitan Fabric, que no existe para Minecraft "
                    + profile.minecraftVersion() + ". En esa versión puedes ajustar los gráficos y la memoria.", "muted"));
            return;
        }
        window.run(() -> engine.state(profile), this::show, e -> window.error("No se pudo leer el perfil", e));
    }

    private void show(PerformanceState state) {
        CheckBox enabled = new CheckBox("Usar optimizaciones en este perfil");
        enabled.setSelected(state.enabled());
        enabled.setOnAction(e -> change(() -> engine.setEnabled(profile, enabled.isSelected())));
        CheckBox beta = new CheckBox("Aceptar versiones beta si no hay una estable");
        beta.setSelected(state.beta());
        beta.setOnAction(e -> change(() -> engine.setBeta(profile, beta.isSelected())));

        VBox rows = new VBox();
        for (PerformanceMod mod : PerformanceMod.ALL) {
            rows.getChildren().add(row(state, mod));
        }
        rows.setDisable(!state.enabled());

        HBox actions = Ui.row(Ui.button(state.current() == null ? "Descargar ahora" : "Buscar actualizaciones", this::check));
        if (state.previous() != null) {
            actions.getChildren().add(Ui.button("Volver a la versión anterior", this::rollback, "quiet"));
        }
        view.getChildren().setAll(new VBox(Ui.S, enabled, beta), actions, updates, rows);
        if (!state.history().isEmpty()) {
            VBox history = new VBox(Ui.S);
            state.history().stream().limit(5).forEach(c -> history.getChildren().add(Ui.paragraph(
                    HubCatalog.date(c.date()) + "   " + String.join(",  ", c.lines()), "muted", "small")));
            view.getChildren().add(Ui.section("Cambios", history));
        }
        view.disableProperty().bind(window.game.busy);
    }

    private HBox row(PerformanceState state, PerformanceMod mod) {
        Optional<ModSet.Entry> installed = state.current() == null ? Optional.empty() : state.current().find(mod.project());
        boolean missing = state.current() != null && state.current().missing().contains(mod.name());
        CheckBox use = new CheckBox();
        use.setSelected(state.uses(mod) && !missing);
        use.setDisable(missing);
        use.setAccessibleText("Usar " + mod.name());
        use.setOnAction(e -> {
            change(() -> engine.use(profile, mod, use.isSelected()));
            if (use.isSelected() && installed.isEmpty() && state.current() != null) {
                check(); // hay que buscar una versión que combine con las demás
            }
        });
        String facts = missing ? "No hay versión para Minecraft " + version
                : installed.map(i -> i.version() + (i.stable() ? "" : " beta") + "   ·   " + Ui.size(i.size()) + "   ·   ").orElse("") + mod.license();
        Label purpose = Ui.label(mod.purpose(), "muted");
        VBox text = new VBox(2, Ui.label(mod.name(), "strong"), purpose, Ui.label(facts, "muted", "small"));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = Ui.row(use, text, Ui.button("Ver proyecto", () -> window.host.showDocument(
                installed.map(ModSet.Entry::page).orElse("https://modrinth.com/mod/" + mod.slug())), "quiet"));
        row.setSpacing(Ui.M);
        row.getStyleClass().add("content-row");
        return row;
    }

    private interface Change {
        void run() throws Exception;
    }

    private void change(Change change) {
        window.attempt("No se pudo guardar el cambio", () -> {
            change.run();
            return null;
        });
        fill();
    }

    private void check() {
        updates.getChildren().setAll(Ui.label("Buscando versiones compatibles…", "muted"));
        window.run(() -> engine.check(profile, version), update -> {
            if (update.changes().isEmpty()) {
                updates.getChildren().setAll(Ui.label("Todo está al día.", "muted"));
                return;
            }
            updates.getChildren().setAll(Ui.paragraph(String.join("\n", update.changes())),
                    Ui.row(Ui.button("Aplicar", () -> apply(update), "primary")));
        }, e -> updates.getChildren().setAll(Ui.paragraph("No se puede consultar Modrinth ahora. " + e.getMessage(), "muted")));
    }

    private void apply(PerformanceEngine.Update update) {
        window.services.downloads.add("Optimizaciones para «" + profile.name() + "»", (folder, job) -> {
            job.fetch(engine.downloads(update));
            job.install();
            engine.apply(profile, update, (stage, done, total) -> { });
        });
        updates.getChildren().setAll(Ui.label("Descargando. Puedes seguirlo en Hub, Descargas.", "muted"));
    }

    private void rollback() {
        window.run(() -> {
            engine.rollback(profile, (stage, done, total) -> { });
            return null;
        }, done -> fill(), e -> window.error("No se pudo volver a la versión anterior", e));
    }
}
