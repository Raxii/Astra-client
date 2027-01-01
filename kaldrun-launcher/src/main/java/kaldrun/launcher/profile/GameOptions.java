package kaldrun.launcher.profile;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import kaldrun.launcher.data.JsonFiles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Archivo {@code options.txt} de un perfil. Conserva las líneas que no conoce: lo escribe también Minecraft, y cada
 * versión tiene opciones distintas.
 */
public final class GameOptions {

    private static final Gson GSON = new Gson();

    private final Path file;
    private final Map<String, String> values = new LinkedHashMap<>();

    /** @param profileFolder puede no existir todavía */
    public GameOptions(Path profileFolder) throws IOException {
        this.file = profileFolder.resolve("options.txt");
        if (Files.exists(file)) {
            for (String line : new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\\R")) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    values.put(line.substring(0, colon), line.substring(colon + 1));
                }
            }
        }
    }

    public boolean exists() {
        return Files.exists(file);
    }

    /** Sin las comillas que añaden algunas versiones. Nulo si no está. */
    public String get(String key) {
        String value = values.get(key);
        return value != null && value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")
                ? value.substring(1, value.length() - 1) : value;
    }

    /** Un valor nulo quita la opción, y Minecraft usará la suya. */
    public void set(String key, String value) {
        if (value == null) {
            values.remove(key);
        } else if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Valor no válido para " + key);
        } else {
            values.put(key, value);
        }
    }

    public List<String> list(String key) {
        try {
            String[] items = GSON.fromJson(values.get(key), String[].class);
            return items == null ? List.of() : List.of(items);
        } catch (JsonParseException | NullPointerException e) {
            return List.of();
        }
    }

    public void setList(String key, List<String> items) {
        set(key, GSON.toJson(items));
    }

    public void save() throws IOException {
        StringBuilder text = new StringBuilder();
        values.forEach((key, value) -> text.append(key).append(':').append(value).append('\n'));
        JsonFiles.writeAtomically(file, text.toString().getBytes(StandardCharsets.UTF_8));
    }
}
