package kaldrun.launcher.ui;

import com.google.gson.JsonObject;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.performance.Graphics;
import kaldrun.launcher.performance.Graphics.Clouds;
import kaldrun.launcher.performance.Graphics.Preset;
import kaldrun.launcher.performance.Hardware;
import kaldrun.launcher.performance.PerformanceMod;
import kaldrun.launcher.performance.PerformanceState;
import kaldrun.launcher.profile.GameOptions;
import kaldrun.launcher.profile.Profile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

/** Equipo, ajustes recomendados, gráficos y memoria del perfil activo. Sólo muestra datos leídos o medidos. */
final class PerformancePage {

    private static final int STEP_MB = 256;
    private static final int SLIDER = 420;

    private final MainWindow window;
    private final Profile profile;
    private final GameVersion version;
    private final Hardware hardware = Hardware.detect();
    private final VBox content = new VBox();

    PerformancePage(MainWindow window) {
        this.window = window;
        this.profile = window.services.profiles.selected();
        this.version = window.services.catalog.find(profile.minecraftVersion()).orElse(null);
    }

    Region view() {
        if (version == null) {
            content.getChildren().add(Ui.label("No se encuentra Minecraft " + profile.minecraftVersion() + ".", "muted"));
        } else {
            window.attempt("No se pudieron leer las opciones del perfil", () -> {
                content.getChildren().setAll(recommendation(), graphics(read()), memory(), mods(), lastGame(), computer());
                return null;
            });
            content.disableProperty().bind(window.game.busy);
        }
        return Ui.page("Rendimiento", "Ajustes del perfil «" + profile.name() + "», con Minecraft " + profile.minecraftVersion()
                + ". Ninguno cambia Windows.", content);
    }

    private GameOptions options() throws IOException {
        return new GameOptions(window.services.paths.profile(profile.id()));
    }

    private Graphics read() throws IOException {
        return Graphics.read(options(), version);
    }

    private void write(Graphics graphics) {
        window.attempt("No se pudieron guardar los gráficos", () -> {
            if (window.services.launcher.isRunning()) {
                throw new IOException("Cierra Minecraft antes: al salir sobrescribe sus opciones.");
            }
            GameOptions options = options();
            graphics.write(options, version);
            options.save();
            return null;
        });
        window.show(MainWindow.Page.PERFORMANCE);
    }

    // --- Recomendación

    private int recommendedMemory() {
        return hardware.recommendedMemory(version.modern());
    }

    private Node recommendation() {
        Preset preset = Graphics.recommended(hardware.tier());
        String reason = switch (hardware.tier()) {
            case LOW -> "Este equipo tiene recursos justos, así que conviene dar prioridad a los FPS.";
            case MEDIUM -> "Este equipo es de gama media: puedes mantener una buena imagen.";
            case HIGH -> "Este equipo tiene margen de sobra para una buena imagen.";
        };
        return Ui.section("Para este equipo", Ui.paragraph(reason),
                Ui.paragraph("Ajuste " + name(preset).toLowerCase(java.util.Locale.ROOT) + " y hasta "
                        + Ui.memory(recommendedMemory()) + " de memoria para el juego.", "muted"),
                Ui.row(Ui.button("Aplicar lo recomendado", () -> {
                    if (saveMemory(0, recommendedMemory())) {
                        write(preset.graphics(hardware.tier()));
                    }
                }, "primary"), Ui.button("Buscar texturas ligeras", () -> new HubPage(window).open(HubPage.Tab.PACKS))));
    }

    static String name(Preset preset) {
        return switch (preset) {
            case COMPETITIVE -> "Competitivo";
            case BALANCED -> "Equilibrado";
            case QUALITY -> "Calidad";
        };
    }

    // --- Gráficos

    private Node graphics(Graphics now) {
        Preset current = null;
        for (Preset preset : Preset.values()) {
            if (preset.graphics(hardware.tier()).equals(now)) {
                current = preset;
            }
        }
        HBox presets = Ui.segmented(Preset.values(), current, PerformancePage::name, null, p -> write(p.graphics(hardware.tier())));
        Label custom = Ui.label(current == null ? "Ahora usas ajustes propios." : "", "muted", "small");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("facts");
        grid.setHgap(Ui.M);
        grid.setVgap(Ui.M);
        slider(grid, "Distancia de visión", now.renderDistance(), 2, 32, 1, v -> v + " trozos", v -> with(now, v, now.entityDistance(), now.simulationDistance(), now.maxFps()));
        if (version.released().compareTo("2021-11-30") >= 0) {
            slider(grid, "Distancia de simulación", now.simulationDistance(), 5, 32, 1, v -> v + " trozos", v -> with(now, now.renderDistance(), now.entityDistance(), v, now.maxFps()));
        }
        if (version.released().compareTo("2020-06-23") >= 0) {
            slider(grid, "Distancia de jugadores", now.entityDistance(), 50, 300, 25, v -> v + " %", v -> with(now, now.renderDistance(), v, now.simulationDistance(), now.maxFps()));
        }
        slider(grid, "Límite de FPS", now.maxFps(), 30, Graphics.UNLIMITED, 10, v -> v >= Graphics.UNLIMITED ? "Sin límite" : v + " FPS", v -> with(now, now.renderDistance(), now.entityDistance(), now.simulationDistance(), v));
        choice(grid, "Partículas", new Integer[] {2, 1, 0}, now.particles(), p -> p == 0 ? "Todas" : p == 1 ? "Menos" : "Mínimas", p -> new Graphics(now.renderDistance(), now.simulationDistance(), now.entityDistance(), now.maxFps(), now.vsync(), now.fancy(), now.clouds(), p, now.smoothLighting(), now.entityShadows(), now.biomeBlend()));
        choice(grid, "Nubes", Clouds.values(), now.clouds(), c -> c == Clouds.OFF ? "Sin nubes" : c == Clouds.FAST ? "Rápidas" : "Detalladas", c -> new Graphics(now.renderDistance(), now.simulationDistance(), now.entityDistance(), now.maxFps(), now.vsync(), now.fancy(), c, now.particles(), now.smoothLighting(), now.entityShadows(), now.biomeBlend()));
        HBox flags = Ui.row(
                flag("Hojas y efectos detallados", now.fancy(), f -> new Graphics(now.renderDistance(), now.simulationDistance(), now.entityDistance(), now.maxFps(), now.vsync(), f, now.clouds(), now.particles(), now.smoothLighting(), now.entityShadows(), now.biomeBlend())),
                flag("Luz suave", now.smoothLighting(), f -> new Graphics(now.renderDistance(), now.simulationDistance(), now.entityDistance(), now.maxFps(), now.vsync(), now.fancy(), now.clouds(), now.particles(), f, now.entityShadows(), now.biomeBlend())),
                flag("Sombras", now.entityShadows(), f -> new Graphics(now.renderDistance(), now.simulationDistance(), now.entityDistance(), now.maxFps(), now.vsync(), now.fancy(), now.clouds(), now.particles(), now.smoothLighting(), f, now.biomeBlend())),
                flag("Sincronización vertical", now.vsync(), f -> new Graphics(now.renderDistance(), now.simulationDistance(), now.entityDistance(), now.maxFps(), f, now.fancy(), now.clouds(), now.particles(), now.smoothLighting(), now.entityShadows(), now.biomeBlend())));
        flags.setSpacing(Ui.M);
        return Ui.section("Gráficos", Ui.row(presets, custom), grid, flags, Ui.paragraph("Son las mismas opciones que el menú de "
                + "Minecraft. Lo que cambies allí aparece aquí.", "muted", "small"));
    }

    private static Graphics with(Graphics g, int render, int entity, int simulation, int fps) {
        return new Graphics(render, simulation, entity, fps, g.vsync(), g.fancy(), g.clouds(), g.particles(),
                g.smoothLighting(), g.entityShadows(), g.biomeBlend());
    }

    private void slider(GridPane grid, String name, int value, int min, int max, int step, IntFunction<String> text,
                        IntFunction<Graphics> changed) {
        Slider slider = new Slider(min, max, Math.clamp(value, min, max));
        slider.setBlockIncrement(step);
        GridPane.setHgrow(slider, Priority.ALWAYS);
        slider.setMaxWidth(SLIDER);
        Label amount = Ui.label(text.apply(value), "mono");
        amount.setMinWidth(90);
        slider.valueProperty().addListener((o, before, v) -> amount.setText(text.apply(round(v.doubleValue(), step))));
        Runnable save = () -> {
            int next = round(slider.getValue(), step);
            if (next != value) {
                write(changed.apply(next));
            }
        };
        slider.setOnMouseReleased(e -> save.run());
        slider.setOnKeyReleased(e -> save.run());
        slider.setAccessibleText(name);
        addRow(grid, name, slider, amount);
    }

    private <T> void choice(GridPane grid, String name, T[] options, T current, Function<T, String> text, Function<T, Graphics> changed) {
        addRow(grid, name, Ui.segmented(options, current, text, null, t -> write(changed.apply(t))));
    }

    private CheckBox flag(String name, boolean value, Function<Boolean, Graphics> changed) {
        CheckBox box = new CheckBox(name);
        box.setSelected(value);
        box.setOnAction(e -> write(changed.apply(box.isSelected())));
        return box;
    }

    private static void addRow(GridPane grid, String name, Node... nodes) {
        Label label = Ui.label(name, "muted");
        label.setMinWidth(Region.USE_PREF_SIZE);
        int row = grid.getRowCount();
        grid.add(label, 0, row);
        for (int i = 0; i < nodes.length; i++) {
            grid.add(nodes[i], i + 1, row);
        }
    }

    private static int round(double value, int step) {
        return (int) Math.round(value / step) * step;
    }

    // --- Memoria

    private Node memory() {
        int limit = Math.max(Profile.MIN_MEMORY_MB + STEP_MB, Math.min(hardware.memoryMb() * 3 / 4, 16 * 1024) / STEP_MB * STEP_MB);
        GridPane grid = new GridPane();
        grid.getStyleClass().add("facts");
        grid.setHgap(Ui.M);
        grid.setVgap(Ui.M);
        memorySlider(grid, "Máxima", profile.memoryMb(), Profile.MIN_MEMORY_MB, limit, Ui::memory, v -> saveMemory(Math.min(profile.minMemoryMb(), v), v));
        memorySlider(grid, "Mínima", profile.minMemoryMb(), 0, limit, v -> v == 0 ? "Automática" : Ui.memory(v), v -> saveMemory(v, Math.max(profile.memoryMb(), v)));
        List<Node> nodes = new ArrayList<>(List.of(grid, Ui.row(Ui.button("Usar la recomendada", () -> {
            saveMemory(0, recommendedMemory());
            window.show(MainWindow.Page.PERFORMANCE);
        })), Ui.paragraph("Más memoria no da más FPS: si sobra, las limpiezas de Java son más largas y a Windows le falta.", "muted", "small")));
        if (profile.memoryMb() > hardware.freeMb()) {
            nodes.add(1, Ui.paragraph("Ahora mismo hay " + Ui.memory(hardware.freeMb()) + " libres, menos de lo que puede usar el "
                    + "juego. Cierra otros programas antes de jugar.", "warning"));
        }
        return Ui.section("Memoria", nodes.toArray(Node[]::new));
    }

    private void memorySlider(GridPane grid, String name, int value, int min, int max, IntFunction<String> text, IntFunction<Boolean> save) {
        Slider slider = new Slider(min, max, Math.clamp(value, min, max));
        slider.setBlockIncrement(STEP_MB);
        slider.setAccessibleText("Memoria " + name.toLowerCase(java.util.Locale.ROOT));
        GridPane.setHgrow(slider, Priority.ALWAYS);
        slider.setMaxWidth(SLIDER);
        Label amount = Ui.label(text.apply(value), "mono");
        amount.setMinWidth(90);
        slider.valueProperty().addListener((o, before, v) -> amount.setText(text.apply(round(v.doubleValue(), STEP_MB))));
        Runnable commit = () -> {
            int next = round(slider.getValue(), STEP_MB);
            if (next != value) {
                save.apply(next);
                window.show(MainWindow.Page.PERFORMANCE);
            }
        };
        slider.setOnMouseReleased(e -> commit.run());
        slider.setOnKeyReleased(e -> commit.run());
        addRow(grid, name, slider, amount);
    }

    private boolean saveMemory(int min, int max) {
        return window.attempt("No se pudo guardar la memoria", () -> {
            window.services.profiles.update(profile.withMemory(min, max));
            return null;
        });
    }

    // --- Mods, última partida y equipo

    private Node mods() throws IOException {
        PerformanceState state = window.services.performance.state(profile);
        String text;
        if (!version.fabric()) {
            text = "Minecraft " + version + " no tiene Fabric, así que no admite mods de optimización.";
        } else if (!state.enabled()) {
            text = "Desactivadas en este perfil.";
        } else if (state.current() == null) {
            text = "Se descargarán de Modrinth la primera vez que juegues.";
        } else {
            text = PerformanceMod.ALL.stream().filter(m -> state.uses(m) && state.current().find(m.project()).isPresent())
                    .map(PerformanceMod::name).collect(Collectors.joining(", ")) + ".";
        }
        return Ui.section("Optimizaciones", Ui.paragraph(text), Ui.row(Ui.button("Administrar",
                () -> new HubPage(window).open(HubPage.Tab.PERFORMANCE))));
    }

    /** Lo escribe el cliente al salir de un mundo. */
    private Node lastGame() throws IOException {
        Optional<JsonObject> session = JsonFiles.read(window.services.paths.profile(profile.id()).resolve("config")
                .resolve("kaldrun").resolve("last-session.json"), JsonObject.class);
        if (session.isEmpty() || !session.get().has("average")) {
            return Ui.section("Última partida", Ui.paragraph(version.kaldrun() ? "Aparecerá cuando juegues al menos medio minuto."
                    : "Sólo se mide en las versiones que incluyen el cliente AZKERON.", "muted"));
        }
        JsonObject s = session.get();
        GridPane facts = new GridPane();
        facts.getStyleClass().add("facts");
        facts.setHgap(Ui.XL);
        addRow(facts, "Media", Ui.label(s.get("average").getAsInt() + " FPS", "mono"));
        addRow(facts, "1 % peor", Ui.label(s.get("onePercentLow").getAsInt() + " FPS", "mono"));
        addRow(facts, "Mínimo en un segundo", Ui.label(s.get("minimum").getAsInt() + " FPS", "mono"));
        addRow(facts, "Tiempo medido", Ui.label(s.get("seconds").getAsLong() / 60 + " min " + s.get("seconds").getAsLong() % 60 + " s", "mono"));
        return Ui.section("Última partida", facts);
    }

    private Node computer() {
        GridPane facts = new GridPane();
        facts.getStyleClass().add("facts");
        facts.setHgap(Ui.XL);
        addRow(facts, "Procesador", Ui.label(hardware.processor().isEmpty() ? "Desconocido" : hardware.processor()
                + ", " + hardware.threads() + " hilos"));
        addRow(facts, "Memoria", Ui.label(Ui.memory(hardware.memoryMb()) + ", " + Ui.memory(hardware.freeMb()) + " libres ahora"));
        for (Hardware.Gpu gpu : hardware.gpus()) {
            addRow(facts, "Gráfica", Ui.label(gpu.name() + (gpu.memoryMb() == 0 ? "" : ", " + Ui.memory(gpu.memoryMb()))
                    + (gpu.driver().isEmpty() ? "" : ", controlador " + gpu.driver())));
        }
        Rectangle2D bounds = Screen.getPrimary().getBounds();
        double scale = Screen.getPrimary().getOutputScaleX();
        addRow(facts, "Pantalla", Ui.label(Math.round(bounds.getWidth() * scale) + " × " + Math.round(bounds.getHeight() * scale)));
        addRow(facts, "Sistema", Ui.label(hardware.system()));
        List<Node> nodes = new ArrayList<>(List.of(facts));
        if (hardware.gpus().size() > 1) {
            nodes.add(Ui.paragraph("Con dos gráficas, Windows decide cuál usa el juego. Puedes ver la elegida dentro de Minecraft, en "
                    + "el menú de AZKERON, Rendimiento.", "muted", "small"));
        }
        return Ui.section("Tu equipo", nodes.toArray(Node[]::new));
    }
}
