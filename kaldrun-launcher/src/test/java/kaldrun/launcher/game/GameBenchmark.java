package kaldrun.launcher.game;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.launcher.BuildInfo;
import kaldrun.launcher.content.Modrinth;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.net.Downloader;
import kaldrun.launcher.performance.Graphics;
import kaldrun.launcher.performance.Graphics.Preset;
import kaldrun.launcher.performance.Hardware;
import kaldrun.launcher.performance.PerformanceEngine;
import kaldrun.launcher.performance.PerformanceMod;
import kaldrun.launcher.profile.GameOptions;
import kaldrun.launcher.profile.Profile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

/**
 * Mide el mismo mundo y el mismo recorrido con seis configuraciones. Limita el juego a cuatro procesadores y 2 GB para
 * acercarse a un equipo modesto. Las repeticiones se alternan para que el calor afecte a todas por igual.
 */
final class GameBenchmark {

    private static final List<String> LIMITS = List.of("-XX:ActiveProcessorCount=4");
    private static final int MEMORY = 2048;

    /** @param preset nulo con los gráficos de fábrica */
    private record Scenario(String id, String name, boolean kaldrun, List<String> mods, Preset preset) {
    }

    private GameBenchmark() {
    }

    static boolean run(AppPaths paths, GameInstaller installer, VersionCatalog catalog, Downloader downloader, String id,
                       int runs) throws Exception {
        GameVersion version = catalog.find(id).orElseThrow();
        InstalledGame game = installer.install(version, false, (stage, done, total) -> { });
        // Dynamic FPS limita la ventana sin foco: no interviene en los FPS de una partida y falsearía la prueba.
        List<String> all = PerformanceMod.ALL.stream().filter(m -> m.recommended() && !m.slug().equals("dynamic-fps"))
                .map(PerformanceMod::project).toList();
        List<Scenario> scenarios = List.of(
                new Scenario("fabric", "Fabric limpio", false, List.of(), null),
                new Scenario("sodium", "Sodium", false, List.of(PerformanceMod.SODIUM), null),
                new Scenario("set", "Conjunto AZKERON", true, all, null),
                new Scenario("competitive", "Competitivo", true, all, Preset.COMPETITIVE),
                new Scenario("balanced", "Equilibrado", true, all, Preset.BALANCED),
                new Scenario("quality", "Calidad", true, all, Preset.QUALITY));
        Path out = Path.of(System.getProperty("kaldrun.bench"));
        Files.createDirectories(out);

        Path world = paths.profile("benchworld").resolve("saves").resolve("bench");
        if (Files.notExists(world.resolve("level.dat"))) {
            write(paths.profile("benchworld"), version, null);
            play(paths, game, "benchworld", "prepare", out.resolve("prepare.json"));
        }
        PerformanceEngine engine = new PerformanceEngine(paths, downloader, new Modrinth(downloader),
                BuildInfo.load().fabricLoader(), installer::ownMods, () -> false);
        for (int run = 1; run <= runs; run++) {
            for (Scenario scenario : scenarios) {
                String profile = "bench" + scenario.id();
                Path folder = paths.profile(profile);
                DataCleaner.deleteInside(paths, folder);
                copy(world, folder.resolve("saves").resolve("bench"));
                write(folder, version, scenario.preset());
                Profile state = new Profile(profile, "Medición", id, MEMORY);
                for (PerformanceMod mod : PerformanceMod.ALL) {
                    engine.use(state, mod, scenario.mods().contains(mod.project()));
                }
                List<Path> jars = scenario.mods().isEmpty() ? List.of()
                        : engine.prepare(state, version, false, (stage, done, total) -> { }).jars();
                InstalledGame used = game.withMods(jars);
                if (!scenario.kaldrun()) {
                    used = withoutKaldrun(used);
                }
                int code = play(paths, used, profile, "bench", out.resolve(scenario.id() + "-" + run + ".json"));
                System.out.println("MEDIDO " + scenario.id() + " " + run + " código " + code);
            }
        }
        report(out, scenarios, runs);
        return true;
    }

    private static InstalledGame withoutKaldrun(InstalledGame g) {
        List<Path> mods = g.managedMods().stream().filter(m -> !m.getFileName().toString().startsWith("kaldrun-fabric-")).toList();
        return new InstalledGame(g.version(), g.java(), g.mainClass(), g.classpath(), mods, g.nativeJars(), g.jvmArguments(),
                g.gameArguments(), g.assetIndex(), g.assetsDirectory(), g.resourcesInGame(), g.logging());
    }

    private static int play(AppPaths paths, InstalledGame game, String profile, String mode, Path out) throws Exception {
        List<String> jvm = new ArrayList<>(LIMITS);
        jvm.add("-Xmx" + MEMORY + "M");
        Process process = GameCheck.startDevtools(paths, game, paths.profile(profile), mode, out, jvm);
        if (!process.waitFor(200, TimeUnit.SECONDS)) {
            process.destroy();
        }
        return process.waitFor();
    }

    private static void write(Path folder, GameVersion version, Preset preset) throws IOException {
        Files.createDirectories(folder);
        GameOptions options = new GameOptions(folder);
        Graphics normal = Graphics.read(options, version);
        Graphics graphics = preset != null ? preset.graphics(Hardware.Tier.LOW) : new Graphics(normal.renderDistance(),
                normal.simulationDistance(), normal.entityDistance(), Graphics.UNLIMITED, false, normal.fancy(), normal.clouds(),
                normal.particles(), normal.smoothLighting(), normal.entityShadows(), normal.biomeBlend());
        graphics.write(options, version);
        options.set("pauseOnLostFocus", "false");
        options.set("onboardAccessibility", "false");
        options.set("tutorialStep", "none");
        options.save();
    }

    private static void copy(Path from, Path to) throws IOException {
        try (Stream<Path> files = Files.walk(from)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                Path target = to.resolve(from.relativize(file).toString());
                if (Files.isDirectory(file)) {
                    Files.createDirectories(target);
                } else if (!file.getFileName().toString().equals("session.lock")) {
                    Files.copy(file, target);
                }
            }
        }
    }

    private static void report(Path out, List<Scenario> scenarios, int runs) throws IOException {
        StringBuilder text = new StringBuilder("| Configuración | Isla FPS | Isla 1 % peor | Vuelo FPS | Vuelo 1 % peor | Vuelo ms | "
                + "CPU (núcleos) | Memoria viva MB | Memoria máx. MB | Inicio s | Mundo s | Repeticiones |\n|" + "---|".repeat(12) + "\n");
        for (Scenario scenario : scenarios) {
            List<JsonObject> results = new ArrayList<>();
            for (int run = 1; run <= runs; run++) {
                Path file = out.resolve(scenario.id() + "-" + run + ".json");
                if (Files.exists(file)) {
                    results.add(JsonParser.parseString(Files.readString(file)).getAsJsonObject());
                }
            }
            if (results.isEmpty()) {
                text.append("| ").append(scenario.name()).append(" | sin datos |\n");
                continue;
            }
            text.append("| ").append(scenario.name());
            for (String path : List.of("island.fps", "island.low1", "flight.fps", "flight.low1", "flight.frameMs", "flight.cpuCores",
                    "heapLiveMb", "heapMaxMb", "startMs", "worldMs")) {
                double[] values = results.stream().mapToDouble(value(path)).sorted().toArray();
                double scale = path.endsWith("startMs") || path.equals("worldMs") ? 1000 : 1;
                int decimals = path.matches(".*(frameMs|cpuCores)") ? 2 : scale > 1 ? 1 : 0;
                String number = "%." + decimals + "f";
                text.append(" | ").append(String.format(Locale.ROOT, number + " (" + number + "–" + number + ")",
                        values[values.length / 2] / scale, values[0] / scale, values[values.length - 1] / scale));
            }
            text.append(" | ").append(results.size()).append(" |\n");
            text.append("<!-- ").append(scenario.id()).append(" ticks sin foco ").append(results.stream().map(r -> r.get("unfocusedTicks").getAsString()).toList())
                    .append(" ").append(results.getFirst().get("gpu").getAsString()).append(" ").append(results.getFirst().get("width")).append("x")
                    .append(results.getFirst().get("height")).append(" -->\n");
        }
        Files.writeString(out.resolve("resultados.md"), text);
        System.out.println(text);
    }

    private static ToDoubleFunction<JsonObject> value(String path) {
        String[] parts = path.split("\\.");
        return json -> parts.length == 1 ? json.get(parts[0]).getAsDouble() : json.getAsJsonObject(parts[0]).get(parts[1]).getAsDouble();
    }
}
