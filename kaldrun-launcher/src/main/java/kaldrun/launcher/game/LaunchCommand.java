package kaldrun.launcher.game;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.profile.Profile;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Construye la línea de comandos del juego a partir de los metadatos oficiales. */
final class LaunchCommand {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([a-zA-Z_]+)}");
    /** Identificadores de telemetría opcionales: se omiten junto con su opción. */
    private static final List<String> OMITTED = List.of("${clientid}", "${auth_xuid}");

    private LaunchCommand() {
    }

    static Path natives(AppPaths paths, GameVersion version) {
        return paths.game().resolve("natives").resolve(version.id());
    }

    static List<String> build(InstalledGame game, Profile profile, Session session, AppPaths paths,
                              String launcherVersion) {
        Path natives = natives(paths, game.version());
        Map<String, String> values = Map.ofEntries(
                Map.entry("auth_player_name", session.playerName()),
                Map.entry("auth_uuid", session.playerId()),
                Map.entry("auth_access_token", session.accessToken()),
                Map.entry("user_type", "msa"),
                Map.entry("version_name", game.version().id()),
                Map.entry("version_type", "release"),
                Map.entry("game_directory", paths.profile(profile.id()).toString()),
                Map.entry("assets_root", paths.game().resolve("assets").toString()),
                Map.entry("assets_index_name", game.assetIndex()),
                Map.entry("natives_directory", natives.toString()),
                Map.entry("launcher_name", "kaldrun"),
                Map.entry("launcher_version", launcherVersion),
                Map.entry("classpath", join(game.classpath())),
                // Versiones antiguas
                Map.entry("auth_session", "token:" + session.accessToken() + ":" + session.playerId()),
                Map.entry("user_properties", "{}"),
                Map.entry("game_assets", String.valueOf(game.assetsDirectory())));

        List<String> command = new ArrayList<>();
        command.add(game.java().toString());
        command.add("-Xmx" + profile.memoryMb() + "M");
        if (profile.minMemoryMb() > 0) {
            command.add("-Xms" + profile.minMemoryMb() + "M");
        }
        // Mantiene dentro de nuestra carpeta los temporales del juego y de la JVM.
        command.add("-XX:-UsePerfData");
        command.add("-Djava.io.tmpdir=" + natives);
        if (!game.managedMods().isEmpty()) {
            command.add("-Dfabric.addMods=" + join(game.managedMods()));
        }
        if (game.logging() != null) {
            command.add(game.logging());
        }
        game.jvmArguments().forEach(a -> command.add(substitute(a, values)));
        command.add(game.mainClass());
        for (String argument : game.gameArguments()) {
            if (OMITTED.contains(argument)) {
                command.removeLast();
            } else {
                command.add(substitute(argument, values));
            }
        }
        if (profile.resolution() != null) {
            String[] size = profile.resolution().split("x");
            command.addAll(List.of("--width", size[0], "--height", size[1]));
        }
        return command;
    }

    private static String substitute(String argument, Map<String, String> values) {
        return PLACEHOLDER.matcher(argument).replaceAll(match -> {
            String value = values.get(match.group(1));
            if (value == null) {
                throw new IllegalArgumentException("Argumento de Minecraft desconocido: " + argument);
            }
            return Matcher.quoteReplacement(value);
        });
    }

    private static String join(List<Path> files) {
        return files.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
    }
}
