package kaldrun.launcher.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * Lo que se puede saber de un paquete de recursos sin abrir el juego.
 *
 * @param format     {@code pack_format} declarado, o 0 si no lo indica
 * @param resolution lado en píxeles de la mayoría de texturas de bloques, o 0 si no cambia ninguna
 * @param icon       contenido de {@code pack.png}, o nulo
 */
public record PackInfo(String description, int format, int resolution, byte[] icon) {

    private static final int MAX_ICON = 2 * 1024 * 1024;
    private static final int SAMPLES = 60;

    public static PackInfo read(Path zip) throws IOException {
        try (ZipFile file = new ZipFile(zip.toFile())) {
            ZipEntry meta = file.getEntry("pack.mcmeta");
            if (meta == null) {
                throw new IOException(zip.getFileName() + " no es un paquete de recursos: falta pack.mcmeta");
            }
            JsonObject pack = JsonParser.parseString(new String(content(file, meta, 256 * 1024), StandardCharsets.UTF_8)
                    .replaceFirst("^\uFEFF", "")).getAsJsonObject().getAsJsonObject("pack");
            ZipEntry icon = file.getEntry("pack.png");
            return new PackInfo(plain(pack.get("description")), format(pack), resolution(file),
                    icon == null || icon.getSize() > MAX_ICON ? null : content(file, icon, MAX_ICON));
        } catch (ZipException e) {
            throw new IOException(zip.getFileName() + " no es un ZIP válido", e);
        } catch (RuntimeException e) {
            throw new IOException(zip.getFileName() + " tiene un pack.mcmeta que no se puede leer", e);
        }
    }

    /** Un shader es un ZIP con una carpeta {@code shaders}, a veces dentro de otra. */
    static void requireShader(Path zip) throws IOException {
        try (ZipFile file = new ZipFile(zip.toFile())) {
            if (file.stream().noneMatch(e -> e.getName().startsWith("shaders/") || e.getName().matches("[^/]+/shaders/.*"))) {
                throw new IOException(zip.getFileName() + " no es un paquete de shaders: falta la carpeta shaders");
            }
        } catch (ZipException e) {
            throw new IOException(zip.getFileName() + " no es un ZIP válido", e);
        }
    }

    /** Comprueba que el contenido es del tipo esperado, sea cual sea su nombre. */
    static void require(ContentType type, Path file) throws IOException {
        if (!Files.isRegularFile(file) || !file.getFileName().toString().endsWith(type.extension)) {
            throw new IOException(file.getFileName() + " no es un archivo " + type.extension);
        }
        switch (type) {
            case MOD -> ModFile.read(file);
            case RESOURCE_PACK -> read(file);
            case SHADER -> requireShader(file);
            case MODPACK -> { } // lo valida Modpack al leer su índice
        }
    }

    private static int format(JsonObject pack) {
        for (String key : new String[] {"pack_format", "max_format"}) {
            JsonElement value = pack.get(key);
            if (value != null && value.isJsonPrimitive()) {
                return value.getAsInt();
            }
        }
        return 0;
    }

    /** La descripción puede ser un texto o un componente de chat; los códigos de color sobran aquí. */
    private static String plain(JsonElement description) {
        if (description == null || description.isJsonNull()) {
            return "";
        }
        if (description.isJsonPrimitive()) {
            return description.getAsString().replaceAll("§.", "").strip();
        }
        StringBuilder text = new StringBuilder();
        if (description.isJsonArray()) {
            description.getAsJsonArray().forEach(e -> text.append(plain(e)));
        } else {
            JsonObject object = description.getAsJsonObject();
            text.append(plain(object.get("text"))).append(plain(object.get("extra")));
        }
        return text.toString();
    }

    private static int resolution(ZipFile file) throws IOException {
        Map<Integer, Integer> widths = new HashMap<>();
        int samples = 0;
        for (var entries = file.entries(); entries.hasMoreElements() && samples < SAMPLES; ) {
            ZipEntry entry = entries.nextElement();
            if (!entry.getName().matches("assets/minecraft/textures/blocks?/[^/]+\\.png")) {
                continue;
            }
            try (InputStream in = file.getInputStream(entry)) {
                byte[] header = in.readNBytes(24); // firma, longitud, "IHDR" y ancho
                if (header.length == 24) {
                    widths.merge(ByteBuffer.wrap(header).getInt(16), 1, Integer::sum);
                    samples++;
                }
            }
        }
        return widths.isEmpty() ? 0 : Collections.max(widths.entrySet(), Map.Entry.comparingByValue()).getKey();
    }

    private static byte[] content(ZipFile file, ZipEntry entry, int limit) throws IOException {
        try (InputStream in = file.getInputStream(entry)) {
            byte[] bytes = in.readNBytes(limit + 1);
            if (bytes.length > limit) {
                throw new IOException(entry.getName() + " es demasiado grande");
            }
            return bytes;
        }
    }
}
