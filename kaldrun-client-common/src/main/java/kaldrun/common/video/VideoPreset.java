package kaldrun.common.video;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.common.video.VideoSettings.Option;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Ajuste gráfico predefinido. Los valores están en graphics.json, que también usa el launcher. */
public enum VideoPreset {

    COMPETITIVE, BALANCED, QUALITY;

    private static final List<String> CLOUDS = List.of("OFF", "FAST", "FANCY");
    private static final JsonObject VALUES = read();

    private static JsonObject read() {
        try (Reader in = new InputStreamReader(VideoPreset.class.getResourceAsStream("/kaldrun/graphics.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException("Falta graphics.json", e);
        }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** @param low si el equipo tiene recursos justos */
    public int value(Option option, boolean low) {
        JsonElement value = VALUES.getAsJsonObject(id()).getAsJsonObject(low ? "low" : "normal").get(option.id);
        if (option == Option.CLOUDS) {
            return CLOUDS.indexOf(value.getAsString());
        }
        return value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() ? 1 : 0 : value.getAsInt();
    }

    public boolean matches(VideoSettings settings, boolean low) {
        for (Option option : Option.values()) {
            if (settings.get(option) != value(option, low)) {
                return false;
            }
        }
        return true;
    }

    public void apply(VideoSettings settings, boolean low) {
        for (Option option : Option.values()) {
            settings.set(option, value(option, low));
        }
        settings.apply();
    }
}
