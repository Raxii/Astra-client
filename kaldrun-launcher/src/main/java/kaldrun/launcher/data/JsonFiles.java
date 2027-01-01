package kaldrun.launcher.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Lectura y escritura de configuración. La escritura es atómica para no dejar archivos a medias. */
public final class JsonFiles {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private JsonFiles() {
    }

    /** Vacío si el archivo no existe; si está dañado se conserva con extensión {@code .corrupt}. */
    public static <T> Optional<T> read(Path file, Class<T> type) throws IOException {
        String text;
        try {
            text = Files.readString(file);
        } catch (NoSuchFileException e) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(GSON.fromJson(text, type));
        } catch (RuntimeException e) { // Gson envuelve así los valores que rechaza el constructor de un registro
            Files.move(file, file.resolveSibling(file.getFileName() + ".corrupt"), StandardCopyOption.REPLACE_EXISTING);
            return Optional.empty();
        }
    }

    public static void write(Path file, Object value) throws IOException {
        writeAtomically(file, GSON.toJson(value).getBytes(StandardCharsets.UTF_8));
    }

    public static void writeAtomically(Path file, byte[] content) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".new");
        Files.write(temporary, content);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
