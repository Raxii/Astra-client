package kaldrun.launcher.performance;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.profile.GameOptions;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

/**
 * Opciones gráficas de Minecraft que más influyen en los FPS. Se leen y escriben en el {@code options.txt} del perfil,
 * con el formato de cada versión.
 *
 * @param renderDistance     trozos de mundo que se ven
 * @param simulationDistance trozos en los que se mueven las criaturas; no existe antes de 1.18
 * @param entityDistance     porcentaje de la distancia a la que se ven jugadores y criaturas; no existe antes de 1.16
 * @param maxFps             260 significa sin límite
 * @param particles          0 todas, 1 menos, 2 mínimas
 */
public record Graphics(int renderDistance, int simulationDistance, int entityDistance, int maxFps, boolean vsync,
                       boolean fancy, Clouds clouds, int particles, boolean smoothLighting, boolean entityShadows,
                       int biomeBlend) {

    public static final int UNLIMITED = 260;

    public enum Clouds { OFF, FAST, FANCY }

    public enum Preset {
        /** Todo lo que no ayuda a ver a un rival se reduce o se apaga. */
        COMPETITIVE,
        BALANCED,
        QUALITY;

        private static final JsonObject VALUES = read();

        /** El mismo archivo que usa el cliente dentro del juego. */
        private static JsonObject read() {
            try (Reader in = new InputStreamReader(Graphics.class.getResourceAsStream("graphics.json"), StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(in).getAsJsonObject();
            } catch (IOException e) {
                throw new IllegalStateException("Falta graphics.json", e);
            }
        }

        public Graphics graphics(Hardware.Tier tier) {
            return new Gson().fromJson(VALUES.getAsJsonObject(name().toLowerCase(Locale.ROOT))
                    .get(tier == Hardware.Tier.LOW ? "low" : "normal"), Graphics.class);
        }
    }

    public static Preset recommended(Hardware.Tier tier) {
        return tier == Hardware.Tier.LOW ? Preset.COMPETITIVE : Preset.BALANCED;
    }

    /** Lo que falte toma el valor con el que empieza Minecraft. */
    public static Graphics read(GameOptions options, GameVersion version) {
        String clouds = Objects.requireNonNullElse(options.get(cloudsKey(version)), "true");
        String fancy = since(version, V1_21_11) ? flag(options, "cutoutLeaves", true) ? "1" : "0"
                : since(version, V1_16) ? Objects.requireNonNullElse(options.get("graphicsMode"), "1")
                : Objects.requireNonNullElse(options.get("fancyGraphics"), "true").equals("true") ? "1" : "0";
        return new Graphics(number(options, "renderDistance", 12), number(options, "simulationDistance", 12),
                (int) Math.round(decimal(options, "entityDistanceScaling", 1) * 100), number(options, "maxFps", 120),
                flag(options, "enableVsync", true), !fancy.equals("0"),
                clouds.equals("false") ? Clouds.OFF : clouds.equals("fast") ? Clouds.FAST : Clouds.FANCY,
                number(options, "particles", 0), !"0".equals(options.get("ao")) && flag(options, "ao", true),
                flag(options, "entityShadows", true), number(options, "biomeBlendRadius", 2));
    }

    public void write(GameOptions options, GameVersion version) {
        options.set("renderDistance", String.valueOf(renderDistance));
        options.set("maxFps", String.valueOf(maxFps));
        options.set("enableVsync", String.valueOf(vsync));
        options.set("particles", String.valueOf(particles));
        options.set("entityShadows", String.valueOf(entityShadows));
        // Entre 1.19 y 1.19.4 sólo admite números; antes y después, verdadero o falso.
        boolean numeric = since(version, "2022-06-07") && !since(version, "2023-06-02");
        options.set("ao", numeric ? smoothLighting ? "2" : "0" : String.valueOf(smoothLighting));
        String cloudValue = clouds == Clouds.OFF ? "false" : clouds == Clouds.FAST && since(version, "2014-09-02") ? "fast" : "true";
        options.set(cloudsKey(version), since(version, "2022-06-07") ? '"' + cloudValue + '"' : cloudValue);
        if (since(version, V1_21_11)) { // el modo general se dividió en opciones sueltas
            options.set("graphicsPreset", "\"custom\"");
            options.set("cutoutLeaves", String.valueOf(fancy));
            options.set("improvedTransparency", "false");
            options.set("weatherRadius", fancy ? "10" : "5");
        } else if (since(version, V1_16)) {
            options.set("graphicsMode", fancy ? "1" : "0");
        } else {
            options.set("fancyGraphics", String.valueOf(fancy));
        }
        if (since(version, V1_16)) {
            options.set("entityDistanceScaling", String.valueOf(entityDistance / 100.0));
        }
        if (since(version, "2018-07-18")) {
            options.set("biomeBlendRadius", String.valueOf(biomeBlend));
        }
        if (since(version, "2021-11-30")) {
            options.set("simulationDistance", String.valueOf(simulationDistance));
        }
    }

    private static final String V1_16 = "2020-06-23";
    private static final String V1_21_11 = "2025-12-09";

    private static boolean since(GameVersion version, String date) {
        return version.released().compareTo(date) >= 0;
    }

    private static String cloudsKey(GameVersion version) {
        return since(version, "2014-09-02") ? "renderClouds" : "clouds"; // cambió en la 1.8
    }

    private static int number(GameOptions options, String key, int fallback) {
        return (int) decimal(options, key, fallback);
    }

    private static double decimal(GameOptions options, String key, double fallback) {
        try {
            return Double.parseDouble(Objects.requireNonNullElse(options.get(key), ""));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean flag(GameOptions options, String key, boolean fallback) {
        String value = options.get(key);
        return value == null ? fallback : value.equals("true") || value.matches("[12]");
    }
}
