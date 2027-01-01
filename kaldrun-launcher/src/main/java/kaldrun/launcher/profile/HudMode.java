package kaldrun.launcher.profile;

import com.google.gson.JsonObject;
import kaldrun.launcher.data.JsonFiles;

import java.io.IOException;
import java.nio.file.Path;

/** Modo de juego para el que se prepara el HUD. Es la misma elección que hace el menú del juego. */
public enum HudMode {
    GENERAL, BEDWARS, SKYWARS, PRACTICE;

    private static final String KEY = "preset";

    private String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    private static Path file(Path profileFolder) {
        return profileFolder.resolve("config").resolve("kaldrun").resolve("client.json");
    }

    /** @return nulo si el jugador usa una configuración creada por él */
    public static HudMode read(Path profileFolder) throws IOException {
        JsonObject state = JsonFiles.read(file(profileFolder), JsonObject.class).orElseGet(JsonObject::new);
        if (!state.has(KEY) || !state.get(KEY).isJsonPrimitive()) {
            return GENERAL;
        }
        for (HudMode mode : values()) {
            if (mode.id().equals(state.get(KEY).getAsString())) {
                return mode;
            }
        }
        return null;
    }

    /** El cliente la lee al arrancar. Los ajustes de cada configuración no se tocan. */
    public void select(Path profileFolder) throws IOException {
        JsonObject state = JsonFiles.read(file(profileFolder), JsonObject.class).orElseGet(JsonObject::new);
        state.addProperty("format", 1);
        state.addProperty(KEY, id());
        JsonFiles.write(file(profileFolder), state);
    }
}
