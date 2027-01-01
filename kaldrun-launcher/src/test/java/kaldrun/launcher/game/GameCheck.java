package kaldrun.launcher.game;

import kaldrun.launcher.BuildInfo;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.net.Downloader;
import kaldrun.launcher.platform.WindowsDesktop;
import kaldrun.launcher.profile.Profile;

import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Herramienta de desarrollo, ausente del producto: ver la tarea Gradle {@code gameCheck}. Retira las
 * credenciales de la orden, por lo que el juego arranca sin cuenta y no puede entrar en servidores en línea.
 */
final class GameCheck {

    private static final Session NO_ACCOUNT = new Session("", "", "");

    private GameCheck() {
    }

    public static void main(String[] args) throws Exception {
        AppPaths paths = AppPaths.forCurrentUser("AZKERON");
        paths.createRoot();
        Downloader downloader = new Downloader(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL).build());
        GameInstaller installer = new GameInstaller(paths, downloader, ClientMod.locate(), BuildInfo.load().fabricLoader());
        VersionCatalog catalog = new VersionCatalog(paths, downloader);
        catalog.refresh();

        if (args[0].equals("detach")) {
            detach(paths, installer.installed(catalog.find(args[1]).orElseThrow()).orElseThrow());
            return;
        }
        boolean ok = args[0].equals("metadata") ? metadata(paths, installer, catalog)
                : args[0].equals("mods") ? mods(paths, installer, catalog, Arrays.asList(args).subList(1, args.length))
                : args[0].equals("bench") ? GameBenchmark.run(paths, installer, catalog, downloader, args[1], Integer.parseInt(args[2]))
                : args[0].equals("shots") ? shots(paths, installer, catalog, Arrays.asList(args).subList(1, args.length))
                : run(paths, installer, catalog, Arrays.asList(args).subList(1, args.length));
        System.exit(ok ? 0 : 1);
    }

    private static boolean metadata(AppPaths paths, GameInstaller installer, VersionCatalog catalog) {
        int failed = 0;
        for (GameVersion version : catalog.all()) {
            try {
                installer.fetchMetadata(version);
                List<String> command = command(paths, installer.describe(version));
                if (command.stream().anyMatch(a -> a.contains("${"))) {
                    throw new IllegalStateException("queda un marcador sin sustituir");
                }
            } catch (Exception e) {
                failed++;
                System.out.println("FALLO " + version + ": " + e);
            }
        }
        System.out.println("METADATOS " + catalog.all().size() + " versiones, " + failed + " fallos");
        return failed == 0;
    }

    private static boolean run(AppPaths paths, GameInstaller installer, VersionCatalog catalog, List<String> ids)
            throws Exception {
        boolean ok = true;
        for (String id : ids) {
            GameVersion version = catalog.find(id).orElseThrow();
            long start = System.nanoTime();
            InstalledGame game = installer.install(version, false, (stage, done, total) -> { });
            System.out.printf("INSTALADA %s en %d s%n", id, (System.nanoTime() - start) / 1_000_000_000);
            if (installer.installed(version).isEmpty()) {
                throw new IllegalStateException("installed() no reconoce la instalación de " + id);
            }
            ok &= starts(paths, game);
        }
        return ok;
    }

    /** Abre a la vez cada versión con todas las optimizaciones, y la primera también con Iris y un shader. */
    private static boolean mods(AppPaths paths, GameInstaller installer, VersionCatalog catalog, List<String> ids) throws Exception {
        kaldrun.launcher.Services s = new kaldrun.launcher.Services(BuildInfo.load(), paths);
        List<Path> logs = new ArrayList<>();
        List<ProcessBuilder> ready = new ArrayList<>();
        for (int i = -1; i < ids.size(); i++) {
            GameVersion version = catalog.find(ids.get(Math.max(i, 0))).orElseThrow();
            InstalledGame game = installer.install(version, false, (stage, done, total) -> { });
            Profile profile = new Profile((i < 0 ? "shader" : "mods") + version.id().replace(".", ""), "Prueba", version.id(), 2560);
            kaldrun.launcher.data.DataCleaner.deleteInside(paths, paths.profile(profile.id()));
            if (i < 0) {
                s.performance.use(profile, kaldrun.launcher.performance.PerformanceMod.ALL.getLast(), true);
                addShader(s, profile, version);
            }
            s.applyGraphics(profile, version, kaldrun.launcher.performance.Graphics.Preset.COMPETITIVE);
            var loadout = s.performance.prepare(profile, version, false, (stage, done, total) -> { });
            System.out.println("MODS " + profile.id() + ": " + loadout.jars().size() + " " + loadout.notes() + " sin versión: "
                    + s.performance.state(profile).current().missing());
            game = game.withMods(loadout.jars());
            List<String> command = withoutAccount(LaunchCommand.build(game, profile, NO_ACCOUNT, paths, "check"), game);
            Files.createDirectories(LaunchCommand.natives(paths, version));
            Path log = paths.profile(profile.id()).resolve("salida.log");
            logs.add(log);
            ready.add(new ProcessBuilder(command).directory(paths.profile(profile.id()).toFile()).redirectErrorStream(true)
                    .redirectOutput(log.toFile()));
        }
        List<Process> games = new ArrayList<>();
        for (ProcessBuilder game : ready) {
            games.add(game.start());
        }
        boolean ok = true;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(80);
        for (int i = 0; i < games.size(); i++) {
            String text = "";
            while (games.get(i).isAlive() && !text.contains("Sound engine started") && System.nanoTime() < deadline) {
                Thread.sleep(500);
                text = Files.readString(logs.get(i), java.nio.charset.StandardCharsets.ISO_8859_1);
            }
            Thread.sleep(3000); // los errores al dibujar el menú llegan después
            boolean started = games.get(i).isAlive() && text.contains("Sound engine started");
            ok &= started;
            System.out.println((started ? "ARRANCA " : "FALLO ") + logs.get(i).getParent().getFileName());
            Files.readString(logs.get(i), java.nio.charset.StandardCharsets.ISO_8859_1).lines()
                    .filter(l -> l.contains("/ERROR]") || l.contains("shaderpack") || l.contains("Mixin apply") || l.contains("Loading ") && l.contains(" mods"))
                    .limit(12).forEach(l -> System.out.println("   " + l));
        }
        games.forEach(Process::destroy);
        return ok;
    }

    private static void addShader(kaldrun.launcher.Services s, Profile profile, GameVersion version) throws Exception {
        var plan = s.content.plan(profile, version, s.modrinth.project("HVnmMxH1"), null); // Complementary Reimagined
        var job = s.downloads.add(plan.title(), s.content.install(plan));
        while (job.state() != kaldrun.launcher.content.DownloadQueue.State.DONE) {
            if (job.error() != null) {
                throw new IllegalStateException(job.error());
            }
            Thread.sleep(50);
        }
        var type = kaldrun.launcher.content.ContentType.SHADER;
        s.content.setEnabled(profile, version, s.content.entries(profile, version, type).getFirst(), true);
    }

    /** Captura HUD, menús, cosméticos y emotes dentro del juego, con todas las versiones a la vez. */
    private static boolean shots(AppPaths paths, GameInstaller installer, VersionCatalog catalog, List<String> ids)
            throws Exception {
        List<Process> games = new ArrayList<>();
        for (String id : ids) {
            InstalledGame game = installer.install(catalog.find(id).orElseThrow(), false, (stage, done, total) -> { });
            Path directory = paths.profile(profile(game.version()).id());
            kaldrun.launcher.data.DataCleaner.deleteInside(paths, directory); // sin ajustes de la vez anterior
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("options.txt"), """
                    pauseOnLostFocus:false
                    onboardAccessibility:false
                    tutorialStep:none
                    skipMultiplayerWarning:true
                    lang:es_es
                    guiScale:2
                    renderDistance:6
                    """);
            games.add(startDevtools(paths, game, directory, "shots", Path.of(System.getProperty("kaldrun.shots"), id), List.of()));
        }
        boolean ok = true;
        for (int i = 0; i < ids.size(); i++) {
            if (!games.get(i).waitFor(150, TimeUnit.SECONDS)) {
                games.get(i).destroy();
            }
            int code = games.get(i).waitFor();
            System.out.println("CAPTURAS " + ids.get(i) + " código " + code);
            ok &= code == 0;
        }
        return ok;
    }

    /** Inicia el juego sin cuenta con el mod de desarrollo y espera a que se cierre solo. */
    static Process startDevtools(AppPaths paths, InstalledGame game, Path directory, String mode, Path out,
                                 List<String> jvm) throws Exception {
        Files.createDirectories(directory);
        Files.createDirectories(LaunchCommand.natives(paths, game.version()));
        List<String> command = new ArrayList<>(withoutAccount(paths, game));
        Path devtools = Path.of(System.getProperty("kaldrun.devtools.root"), "kaldrun-fabric-" + game.version(), "build", "devtools");
        try (var jars = Files.list(devtools)) {
            Path jar = jars.filter(f -> f.toString().endsWith("-devtools.jar"))
                    .max(java.util.Comparator.comparing(f -> f.toFile().lastModified())).orElseThrow();
            command.replaceAll(a -> a.startsWith("-Dfabric.addMods=") ? a + java.io.File.pathSeparator + jar : a);
        }
        List<String> extra = new ArrayList<>(jvm);
        extra.add("-Dkaldrun.dev=" + mode);
        extra.add("-Dkaldrun.dev.out=" + out);
        command.addAll(1, extra);
        command.set(command.indexOf("--gameDir") + 1, directory.toString());
        command.addAll(List.of("--width", "1280", "--height", "720"));
        Path log = directory.resolve("devtools-" + mode + ".log");
        return new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true)
                .redirectOutput(log.toFile()).start();
    }

    /** Sale en cuanto aparece la ventana, como hace el launcher: el juego tiene que seguir abierto. */
    private static void detach(AppPaths paths, InstalledGame game) throws Exception {
        Process process = new GameLauncher(paths, "check").start(withoutAccount(paths, game), game, profile(game.version()));
        while (!WindowsDesktop.hasVisibleWindow(process.pid())) {
            if (process.waitFor(300, TimeUnit.MILLISECONDS)) {
                throw new IllegalStateException("El juego se cerró con el código " + process.exitValue());
            }
        }
        System.out.println("PID " + process.pid());
    }

    private static List<String> withoutAccount(AppPaths paths, InstalledGame game) {
        return withoutAccount(command(paths, game), game);
    }

    private static List<String> withoutAccount(List<String> built, InstalledGame game) {
        List<String> command = new ArrayList<>(built);
        for (String option : List.of("--username", "--uuid", "--accessToken", "--session")) {
            int at = command.indexOf(option);
            if (at >= 0) {
                command.subList(at, at + 2).clear();
            }
        }
        if (!game.version().fabric() && !command.contains("--accessToken")) {
            command.addAll(List.of("--accessToken", "")); // opción obligatoria desde 1.6, aquí vacía
        }
        return command;
    }

    private static boolean starts(AppPaths paths, InstalledGame game) throws Exception {
        GameLauncher launcher = new GameLauncher(paths, "check");
        Process process = launcher.start(withoutAccount(paths, game), game, profile(game.version()));
        try {
            long start = System.nanoTime();
            boolean window = false;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(75);
            while (System.nanoTime() < deadline) {
                if (!window && WindowsDesktop.hasVisibleWindow(process.pid())) {
                    window = true;
                    System.out.printf("VENTANA %s a los %d ms%n", game.version(), (System.nanoTime() - start) / 1_000_000);
                }
                String log = Files.readString(launcher.gameLog(), java.nio.charset.StandardCharsets.ISO_8859_1);
                // El motor de sonido se inicia al terminar de cargar, justo antes del menú.
                boolean loaded = log.contains("Sound engine started") || log.contains("Starting up SoundSystem")
                        || log.contains("OpenAL initialized");
                boolean mod = !game.version().kaldrun() || log.contains("Cliente iniciado con");
                if (loaded && mod && window) {
                    System.out.println("ARRANCA " + game.version() + (game.version().kaldrun() ? " con AZKERON" : ""));
                    return true;
                }
                if (process.waitFor(500, TimeUnit.MILLISECONDS)) {
                    break;
                }
            }
            System.out.println("FALLO " + game.version() + (process.isAlive() ? " (tiempo agotado)"
                    : " (código " + process.exitValue() + ")"));
            Files.readString(launcher.gameLog(), java.nio.charset.StandardCharsets.ISO_8859_1).lines()
                    .limit(40).forEach(System.out::println);
            return false;
        } finally {
            process.destroy();
            process.waitFor();
        }
    }

    private static List<String> command(AppPaths paths, InstalledGame game) {
        return LaunchCommand.build(game, profile(game.version()), NO_ACCOUNT, paths, "check");
    }

    private static Profile profile(GameVersion version) {
        return new Profile("check" + version.id().replaceAll("[^a-z0-9]", ""), "Prueba", version.id(), 2048);
    }
}
