package kaldrun.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Lo que declara un mod de Fabric en su {@code fabric.mod.json}. Sólo se leen datos: nunca se ejecuta nada del JAR.
 *
 * @param depends otros mods que necesita, con las versiones admitidas
 * @param breaks  otros mods con los que no funciona
 * @param nested  mods incluidos dentro del mismo archivo
 */
public record ModFile(String id, String name, String version, List<String> provides, Map<String, List<String>> depends,
                      Map<String, List<String>> breaks, List<ModFile> nested) {

    private static final int MAX_METADATA = 1024 * 1024;
    private static final int MAX_NESTED = 64 * 1024 * 1024;
    private static final int MAX_DEPTH = 4;

    /** @throws IOException si no es un mod de Fabric o está dañado */
    public static ModFile read(Path jar) throws IOException {
        try (InputStream in = Files.newInputStream(jar)) {
            ModFile mod = read(in, 0);
            if (mod == null) {
                throw new IOException("No es un mod de Fabric: " + jar.getFileName());
            }
            return mod;
        } catch (RuntimeException e) {
            throw new IOException("No se puede leer el mod " + jar.getFileName(), e);
        }
    }

    private static ModFile read(InputStream jar, int depth) throws IOException {
        JsonObject json = null;
        Map<String, byte[]> jars = new HashMap<>();
        ZipInputStream zip = new ZipInputStream(jar); // lo cierra quien abrió el archivo
        for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
            if (entry.getName().equals("fabric.mod.json")) {
                String text = new String(limited(zip, MAX_METADATA), StandardCharsets.UTF_8);
                json = JsonParser.parseString(text).getAsJsonObject();
            } else if (depth < MAX_DEPTH && entry.getName().endsWith(".jar")) {
                jars.put(entry.getName(), limited(zip, MAX_NESTED));
            }
        }
        if (json == null) {
            return null;
        }
        List<ModFile> nested = new ArrayList<>();
        if (json.get("jars") instanceof JsonArray list) {
            for (JsonElement element : list) {
                byte[] content = jars.get(element.getAsJsonObject().get("file").getAsString());
                ModFile mod = content == null ? null : read(new ByteArrayInputStream(content), depth + 1);
                if (mod != null) {
                    nested.add(mod);
                }
            }
        }
        String id = json.get("id").getAsString();
        return new ModFile(id, json.has("name") ? json.get("name").getAsString() : id, json.get("version").getAsString(),
                strings(json.get("provides")), ranges(json.get("depends")), ranges(json.get("breaks")), List.copyOf(nested));
    }

    private static byte[] limited(InputStream in, int limit) throws IOException {
        byte[] content = in.readNBytes(limit + 1);
        if (content.length > limit) {
            throw new IOException("Archivo interno demasiado grande");
        }
        return content;
    }

    private static Map<String, List<String>> ranges(JsonElement element) {
        Map<String, List<String>> ranges = new LinkedHashMap<>();
        if (element instanceof JsonObject object) {
            object.entrySet().forEach(e -> ranges.put(e.getKey(), strings(e.getValue())));
        }
        return ranges;
    }

    private static List<String> strings(JsonElement element) {
        if (element instanceof JsonArray array) {
            List<String> values = new ArrayList<>();
            array.forEach(v -> values.add(v.getAsString()));
            return List.copyOf(values);
        }
        return element == null || element.isJsonNull() ? List.of() : List.of(element.getAsString());
    }

    /** Añade su identificador, los que sustituye y los de sus mods incluidos. */
    public void collect(Map<String, String> versions) {
        versions.putIfAbsent(id, version);
        provides.forEach(p -> versions.putIfAbsent(p, version));
        nested.forEach(n -> n.collect(versions));
    }

    /**
     * Primer motivo por el que Fabric se negaría a abrir el juego con este mod, o nulo si no hay ninguno.
     *
     * @param loaded versión de cada mod presente, incluido Minecraft
     */
    public String problem(Map<String, String> loaded) {
        for (var entry : depends.entrySet()) {
            String present = loaded.get(entry.getKey());
            if (UNCHECKED.contains(entry.getKey())) {
                continue;
            }
            if (present == null && entry.getKey().startsWith("fabric-") && loaded.containsKey("fabric-api")) {
                continue; // parte de Fabric API
            }
            if (present == null) {
                return name + " necesita " + entry.getKey();
            }
            if (entry.getValue().stream().noneMatch(r -> VersionRange.matches(r, present))) {
                return name + " necesita otra versión de " + entry.getKey();
            }
        }
        for (var entry : breaks.entrySet()) {
            String present = loaded.get(entry.getKey());
            if (present != null && entry.getValue().stream().anyMatch(r -> VersionRange.matches(r, present))) {
                return name + " no es compatible con " + entry.getKey() + " " + present;
            }
        }
        return null;
    }

    /** El launcher ya elige el Java que pide cada versión de Minecraft, y Fabric Loader incluye MixinExtras. */
    private static final Set<String> UNCHECKED = Set.of("java", "mixinextras");
}
