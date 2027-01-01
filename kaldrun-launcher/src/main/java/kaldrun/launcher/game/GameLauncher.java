package kaldrun.launcher.game;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.profile.Profile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Inicia Minecraft. Exige una {@link Session} legítima. */
public final class GameLauncher {

    /** Variables que cambiarían la JVM del juego desde fuera. */
    private static final List<String> JVM_VARIABLES = List.of("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS");

    private final AppPaths paths;
    private final String launcherVersion;

    public GameLauncher(AppPaths paths, String launcherVersion) {
        this.paths = paths;
        this.launcherVersion = launcherVersion;
    }

    public Process start(InstalledGame game, Profile profile, Session session) throws IOException {
        return start(LaunchCommand.build(game, profile, session, paths, launcherVersion), game, profile);
    }

    Process start(List<String> command, InstalledGame game, Profile profile) throws IOException {
        Path natives = LaunchCommand.natives(paths, game.version());
        Path directory = paths.profile(profile.id());
        Files.createDirectories(natives);
        Files.createDirectories(directory);
        Files.createDirectories(paths.logs());
        for (Path jar : game.nativeJars()) {
            extractNatives(jar, natives);
        }
        if (game.resourcesInGame()) {
            copyMissing(game.assetsDirectory(), directory.resolve("resources"));
        }

        ProcessBuilder builder = new ProcessBuilder(command).directory(directory.toFile())
                .redirectErrorStream(true).redirectOutput(gameLog().toFile());
        Map<String, String> environment = builder.environment();
        JVM_VARIABLES.forEach(environment::remove);
        environment.put("TEMP", natives.toString());
        environment.put("TMP", natives.toString());
        return builder.start();
    }

    private static void extractNatives(Path jar, Path target) throws IOException {
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(jar))) {
            for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
                if (!entry.getName().endsWith(".dll")) {
                    continue;
                }
                Path file = AppPaths.inside(target, entry.getName());
                if (!Files.exists(file)) { // puede estar en uso por otra partida
                    Files.createDirectories(file.getParent());
                    Files.copy(in, file);
                }
            }
        }
    }

    private static void copyMissing(Path source, Path target) throws IOException {
        try (Stream<Path> files = Files.walk(source)) {
            for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                Path copy = target.resolve(source.relativize(file));
                if (!Files.exists(copy)) {
                    Files.createDirectories(copy.getParent());
                    Files.copy(file, copy);
                }
            }
        }
    }

    /** Si hay una partida abierta, aunque la iniciara un launcher que ya se cerró. */
    public boolean isRunning() {
        Path runtimes = paths.runtimes();
        return ProcessHandle.allProcesses().anyMatch(p -> p.info().command().map(Path::of).filter(c -> c.startsWith(runtimes)).isPresent());
    }

    /** Salida de la última partida; se sobrescribe en cada inicio. */
    public Path gameLog() {
        return paths.logs().resolve("game.log");
    }
}
