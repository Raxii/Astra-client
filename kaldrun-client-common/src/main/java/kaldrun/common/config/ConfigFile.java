package kaldrun.common.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Lectura tolerante y escritura atómica de un objeto JSON. */
public final class ConfigFile {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final long MAX_BYTES = 256 * 1024;

    private ConfigFile() {
    }

    /** Objeto vacío si no existe. Si está dañado se aparta con el sufijo {@code .corrupt}. */
    public static JsonObject read(Path file) throws IOException {
        if (!Files.exists(file)) {
            return new JsonObject();
        }
        try {
            if (Files.size(file) > MAX_BYTES) {
                throw new IllegalStateException("Archivo demasiado grande");
            }
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (RuntimeException | java.nio.charset.CharacterCodingException e) {
            Files.move(file, file.resolveSibling(file.getFileName() + ".corrupt"), StandardCopyOption.REPLACE_EXISTING);
            return new JsonObject();
        }
    }

    public static void write(Path file, JsonObject json) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(temporary, text(json).getBytes(StandardCharsets.UTF_8));
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    static String text(JsonObject json) {
        return GSON.toJson(json);
    }
}
