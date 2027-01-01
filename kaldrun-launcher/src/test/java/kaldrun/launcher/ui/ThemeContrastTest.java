package kaldrun.launcher.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Contraste mínimo WCAG 2.2 AA: 4,5 en texto y 3 en bordes de controles e iconos. */
class ThemeContrastTest {

    private static final Pattern TOKEN = Pattern.compile("(-k-[a-z-]+):\\s*#([0-9A-F]{6});");

    @ParameterizedTest
    @ValueSource(strings = {"light-theme.css", "dark-theme.css"})
    void coloursAreReadable(String sheet) throws IOException {
        Map<String, Integer> colours = tokens(sheet);
        for (String background : new String[] {"-k-bg", "-k-bg-alt", "-k-surface", "-k-hover", "-k-track",
                "-k-accent-soft"}) {
            atLeast(4.5, colours, "-k-text", background);
            atLeast(4.5, colours, "-k-muted", background);
        }
        for (String background : new String[] {"-k-bg", "-k-surface", "-k-accent-soft"}) {
            atLeast(4.5, colours, "-k-accent", background);
        }
        for (String background : new String[] {"-k-bg", "-k-surface", "-k-hover"}) {
            atLeast(4.5, colours, "-k-danger", background);
        }
        atLeast(4.5, colours, "-k-text", "-k-thumb");
        atLeast(4.5, colours, "-k-warning", "-k-bg");
        atLeast(4.5, colours, "-k-on-accent", "-k-accent");
        atLeast(4.5, colours, "-k-on-accent", "-k-accent-hover");
        atLeast(3, colours, "-k-control-border", "-k-bg");
        atLeast(3, colours, "-k-control-border", "-k-surface");
    }

    @Test
    void bothThemesDefineTheSameTokensAndComponentsHaveNone() throws IOException {
        assertEquals(tokens("light-theme.css").keySet(), tokens("dark-theme.css").keySet());
        assertFalse(Pattern.compile("#[0-9A-Fa-f]{3,8}\\b|rgba?\\(").matcher(read("launcher.css")).find(),
                "launcher.css no debe contener colores propios");
    }

    @Test
    void theHomeStageIsDarkInTheLightTheme() throws IOException {
        assertEquals(tokens("dark-theme.css"), tokens(read("light-theme.css").split("\\.stage")[1], "light-theme.css"));
    }

    private static void atLeast(double minimum, Map<String, Integer> colours, String front, String back) {
        double a = luminance(colours.get(front));
        double b = luminance(colours.get(back));
        double ratio = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
        assertTrue(ratio >= minimum, "%s sobre %s: %.2f, mínimo %.1f".formatted(front, back, ratio, minimum));
    }

    private static double luminance(int rgb) {
        return 0.2126 * linear(rgb >> 16 & 255) + 0.7152 * linear(rgb >> 8 & 255) + 0.0722 * linear(rgb & 255);
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static Map<String, Integer> tokens(String sheet) throws IOException {
        return tokens(read(sheet).split("\\.stage")[0], sheet);
    }

    private static Map<String, Integer> tokens(String block, String sheet) {
        Map<String, Integer> found = TOKEN.matcher(block).results().collect(Collectors.toMap(
                (MatchResult m) -> m.group(1), m -> Integer.parseInt(m.group(2), 16)));
        assertFalse(found.isEmpty(), sheet);
        return found;
    }

    private static String read(String name) throws IOException {
        try (InputStream in = ThemeManager.class.getResourceAsStream(name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
