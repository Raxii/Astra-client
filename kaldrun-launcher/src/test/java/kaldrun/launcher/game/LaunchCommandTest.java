package kaldrun.launcher.game;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.profile.Profile;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LaunchCommandTest {

    private static final AppPaths PATHS = AppPaths.forCurrentUser("AZKERON");
    private static final Profile PROFILE = new Profile("p1", "P", "1.21.1", 2048);
    private static final Session SESSION = new Session("uuid1", "Jugador$1", "secreto");

    private static List<String> build(List<String> gameArguments) {
        return build(PROFILE, gameArguments);
    }

    private static List<String> build(Profile profile, List<String> gameArguments) {
        InstalledGame game = new InstalledGame(new GameVersion("1.21.1", "2024-08-08", true), Path.of("javaw.exe"),
                "Main", List.of(Path.of("a.jar"), Path.of("b.jar")), List.of(Path.of("mod.jar")), List.of(),
                List.of("-cp", "${classpath}"), gameArguments, "17", null, false, "-Dlog=x");
        return LaunchCommand.build(game, profile, SESSION, PATHS, "1");
    }

    @Test
    void substitutesValuesAndOmitsTelemetryIds() {
        List<String> command = build(List.of("--username", "${auth_player_name}", "--clientId", "${clientid}",
                "--xuid", "${auth_xuid}", "--accessToken", "${auth_access_token}"));
        assertEquals(List.of("-cp", "a.jar;b.jar", "Main", "--username", "Jugador$1", "--accessToken", "secreto"),
                command.subList(command.indexOf("-cp"), command.size()));
        assertTrue(command.contains("-Xmx2048M"));
        assertTrue(command.contains("-Dfabric.addMods=mod.jar"));
        assertTrue(command.stream().anyMatch(a -> a.startsWith("-Djava.io.tmpdir=" + PATHS.root())));
    }

    @Test
    void windowSizeIsOnlySentWhenChosen() {
        assertFalse(build(List.of()).contains("--width"));
        List<String> command = build(new Profile("p1", "P", "1.21.1", 2048, "1600x900", 1024), List.of());
        assertEquals(List.of("--width", "1600", "--height", "900"), command.subList(command.size() - 4, command.size()));
    }

    @Test
    void unknownPlaceholderIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> build(List.of("${nuevo}")));
    }

    @Test
    void tokensNeverAppearInText() {
        assertFalse(SESSION.toString().contains("secreto"));
    }
}
