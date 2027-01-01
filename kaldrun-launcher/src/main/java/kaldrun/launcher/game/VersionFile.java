package kaldrun.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.net.Download;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Interpreta los JSON de versión de Mojang y de Fabric para Windows x64. */
final class VersionFile {

    /** Biblioteca del classpath; {@code module} es {@code grupo:artefacto[:clasificador]}, sin versión. */
    record Library(String module, Download download) {
    }

    private VersionFile() {
    }

    static List<Library> mojangLibraries(JsonObject version, Path libraries) {
        List<Library> result = new ArrayList<>();
        for (JsonElement element : version.getAsJsonArray("libraries")) {
            JsonObject library = element.getAsJsonObject();
            String name = library.get("name").getAsString();
            if (!allowed(library.getAsJsonArray("rules")) || name.endsWith("-arm64") || name.endsWith("-x86")) {
                continue;
            }
            JsonObject artifact = library.getAsJsonObject("downloads").getAsJsonObject("artifact");
            if (artifact == null) {
                continue; // sólo contiene DLL: ver nativeLibraries
            }
            result.add(new Library(module(name), Download.sha1(artifact.get("url").getAsString(),
                    AppPaths.inside(libraries, artifact.get("path").getAsString()),
                    artifact.get("sha1").getAsString(), artifact.get("size").getAsLong())));
        }
        return result;
    }

    static List<Library> fabricLibraries(JsonObject profile, Path libraries) {
        List<Library> result = new ArrayList<>();
        for (JsonElement element : profile.getAsJsonArray("libraries")) {
            JsonObject library = element.getAsJsonObject();
            String name = library.get("name").getAsString();
            String path = mavenPath(name);
            long size = library.has("size") ? library.get("size").getAsLong() : -1;
            result.add(new Library(module(name), Download.sha1(library.get("url").getAsString() + path,
                    AppPaths.inside(libraries, path), library.get("sha1").getAsString(), size)));
        }
        return result;
    }

    /** DLL de las versiones anteriores a 1.19, que se distribuyen como clasificadores aparte. */
    static List<Download> nativeLibraries(JsonObject version, Path libraries) {
        List<Download> result = new ArrayList<>();
        for (JsonElement element : version.getAsJsonArray("libraries")) {
            JsonObject library = element.getAsJsonObject();
            JsonObject natives = library.getAsJsonObject("natives");
            if (natives == null || !natives.has("windows") || !allowed(library.getAsJsonArray("rules"))) {
                continue;
            }
            String classifier = natives.get("windows").getAsString().replace("${arch}", "64");
            JsonObject classifiers = library.getAsJsonObject("downloads").getAsJsonObject("classifiers");
            if (classifiers != null && classifiers.has(classifier)) {
                JsonObject file = classifiers.getAsJsonObject(classifier);
                result.add(Download.sha1(file.get("url").getAsString(),
                        AppPaths.inside(libraries, file.get("path").getAsString()),
                        file.get("sha1").getAsString(), file.get("size").getAsLong()));
            }
        }
        return result;
    }

    /** Une ambas listas; si Fabric trae un módulo, sustituye al de Mojang. */
    static List<Library> merge(List<Library> mojang, List<Library> fabric) {
        Set<String> replaced = fabric.stream().map(Library::module).collect(Collectors.toSet());
        List<Library> merged = new ArrayList<>(fabric);
        mojang.stream().filter(l -> !replaced.contains(l.module())).forEach(merged::add);
        return List.copyOf(merged);
    }

    /** Argumentos {@code jvm} o {@code game}, sin los condicionados a otros sistemas o funciones. */
    static List<String> arguments(JsonObject version, String kind) {
        if (!version.has("arguments")) { // anteriores a 1.13
            return "jvm".equals(kind)
                    ? List.of("-Djava.library.path=${natives_directory}", "-cp", "${classpath}")
                    : List.of(version.get("minecraftArguments").getAsString().split(" "));
        }
        List<String> result = new ArrayList<>();
        JsonArray list = version.getAsJsonObject("arguments").getAsJsonArray(kind);
        if (list == null) {
            return result;
        }
        for (JsonElement element : list) {
            if (element.isJsonPrimitive()) {
                result.add(element.getAsString());
            } else if (allowed(element.getAsJsonObject().getAsJsonArray("rules"))) {
                JsonElement value = element.getAsJsonObject().get("value");
                if (value.isJsonArray()) {
                    value.getAsJsonArray().forEach(v -> result.add(v.getAsString()));
                } else {
                    result.add(value.getAsString());
                }
            }
        }
        return result;
    }

    static String mavenPath(String coordinates) {
        String[] parts = coordinates.split(":");
        if (parts.length < 3 || parts.length > 4) {
            throw new IllegalArgumentException("Coordenadas Maven no válidas: " + coordinates);
        }
        String classifier = parts.length == 4 ? "-" + parts[3] : "";
        return parts[0].replace('.', '/') + "/" + parts[1] + "/" + parts[2] + "/"
                + parts[1] + "-" + parts[2] + classifier + ".jar";
    }

    private static String module(String coordinates) {
        String[] parts = coordinates.split(":");
        return parts[0] + ":" + parts[1] + (parts.length > 3 ? ":" + parts[3] : "");
    }

    /** Se aplica la última regla que coincide; sin reglas, se permite. */
    private static boolean allowed(JsonArray rules) {
        if (rules == null) {
            return true;
        }
        boolean allow = false;
        for (JsonElement element : rules) {
            JsonObject rule = element.getAsJsonObject();
            if (matches(rule)) {
                allow = "allow".equals(rule.get("action").getAsString());
            }
        }
        return allow;
    }

    private static boolean matches(JsonObject rule) {
        if (rule.has("features")) {
            return false; // demo, resolución y quick play no se utilizan
        }
        if (!rule.has("os")) {
            return true;
        }
        JsonObject os = rule.getAsJsonObject("os");
        return (!os.has("name") || "windows".equals(os.get("name").getAsString()))
                && (!os.has("arch") || "x86_64".equals(os.get("arch").getAsString()));
    }
}
