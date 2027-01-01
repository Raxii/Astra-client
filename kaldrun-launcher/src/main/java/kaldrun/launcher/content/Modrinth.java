package kaldrun.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.launcher.net.Downloader;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** API pública de Modrinth. No necesita cuenta ni clave y sólo recibe lo que se busca. */
public final class Modrinth {

    private static final String API = "https://api.modrinth.com/v2/";
    public static final int PAGE_SIZE = 20;

    /** Orden de los resultados. */
    public enum Sort { RELEVANCE, DOWNLOADS, FOLLOWS, UPDATED, NEWEST }

    /**
     * @param project nulo si el autor sólo indicó una versión
     * @param version nulo si sirve cualquiera
     * @param type    {@code required}, {@code optional}, {@code incompatible} o {@code embedded}
     */
    public record Dependency(String project, String version, String type) {
    }

    /** @param published fecha ISO 8601, que se ordena como texto */
    public record Version(String id, String project, String number, boolean stable, String published, String file,
                          String url, String sha512, long size, List<String> minecraft, List<Dependency> dependencies) {
    }

    /** @param license identificador SPDX, o el que haya puesto el autor */
    public record Project(String id, String slug, ContentType type, String title, String description, String author,
                          String icon, long downloads, String updated, String license, List<String> categories,
                          List<String> gallery) {

        public String page() {
            return "https://modrinth.com/" + type.id + "/" + slug;
        }
    }

    /** @param body descripción completa en Markdown */
    public record Details(String body, String license, String licenseUrl, String source, List<String> gallery) {
    }

    public record Results(List<Project> projects, int total) {
    }

    private final Downloader downloader;

    public Modrinth(Downloader downloader) {
        this.downloader = downloader;
    }

    /**
     * @param categories todas deben cumplirse; puede estar vacío
     * @param minecraft  sólo lo que tenga un archivo para esa versión
     */
    public Results search(String text, ContentType type, List<String> categories, String minecraft, Sort sort, int offset)
            throws IOException {
        List<String> facets = new ArrayList<>();
        facets.add("[\"project_type:" + type.id + "\"]");
        facets.add("[\"versions:" + minecraft + "\"]");
        if (type == ContentType.MOD || type == ContentType.MODPACK) {
            facets.add("[\"categories:fabric\"]");
            facets.add("[\"client_side:required\",\"client_side:optional\"]");
        }
        categories.forEach(c -> facets.add("[\"categories:" + c + "\"]"));
        String url = API + "search?limit=" + PAGE_SIZE + "&offset=" + offset + "&index=" + sort.name().toLowerCase(java.util.Locale.ROOT)
                + "&query=" + encode(text) + "&facets=" + encode("[" + String.join(",", facets) + "]");
        return parseResults(downloader.text(url));
    }

    static Results parseResults(String json) throws IOException {
        return parsing(() -> {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            List<Project> projects = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("hits")) {
                JsonObject hit = element.getAsJsonObject();
                projects.add(new Project(text(hit, "project_id"), text(hit, "slug"), ContentType.of(text(hit, "project_type")),
                        text(hit, "title"), text(hit, "description"), text(hit, "author"), text(hit, "icon_url"),
                        hit.get("downloads").getAsLong(), text(hit, "date_modified"), license(text(hit, "license")),
                        strings(hit.get("categories")), strings(hit.get("gallery"))));
            }
            return new Results(List.copyOf(projects), root.get("total_hits").getAsInt());
        });
    }

    public Details details(String project) throws IOException {
        String json = downloader.text(API + "project/" + id(project));
        return parsing(() -> {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonObject license = root.getAsJsonObject("license");
            List<String> gallery = new ArrayList<>();
            root.getAsJsonArray("gallery").forEach(i -> gallery.add(text(i.getAsJsonObject(), "url")));
            String name = text(license, "name");
            return new Details(text(root, "body"), license(name == null || name.isBlank() ? text(license, "id") : name),
                    text(license, "url"), text(root, "source_url"), List.copyOf(gallery));
        });
    }

    /** Datos del proyecto al que pertenece una dependencia. */
    public Project project(String project) throws IOException {
        String json = downloader.text(API + "project/" + id(project));
        return parsing(() -> {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            return new Project(text(root, "id"), text(root, "slug"), ContentType.of(text(root, "project_type")),
                    text(root, "title"), text(root, "description"), "", text(root, "icon_url"),
                    root.get("downloads").getAsLong(), text(root, "updated"), license(text(root.getAsJsonObject("license"), "id")),
                    strings(root.get("categories")), List.of());
        });
    }

    /** Versiones para ese Minecraft y el cargador que corresponde, primero la más reciente. */
    public List<Version> versions(String project, ContentType type, String minecraft) throws IOException {
        return parseVersions(downloader.text(API + "project/" + id(project) + "/version?include_changelog=false&loaders="
                + encode("[\"" + type.loader + "\"]") + "&game_versions=" + encode("[\"" + minecraft + "\"]")));
    }

    public String changelog(String version) throws IOException {
        String json = downloader.text(API + "version/" + id(version));
        return parsing(() -> {
            String text = text(JsonParser.parseString(json).getAsJsonObject(), "changelog");
            return text == null ? "" : text;
        });
    }

    public static List<Version> parseVersions(String json) throws IOException {
        return parsing(() -> {
            List<Version> versions = new ArrayList<>();
            for (JsonElement element : JsonParser.parseString(json).getAsJsonArray()) {
                JsonObject v = element.getAsJsonObject();
                JsonObject file = primary(v.getAsJsonArray("files"));
                if (file == null) {
                    continue;
                }
                List<Dependency> dependencies = new ArrayList<>();
                for (JsonElement d : v.getAsJsonArray("dependencies")) {
                    JsonObject o = d.getAsJsonObject();
                    dependencies.add(new Dependency(text(o, "project_id"), text(o, "version_id"), text(o, "dependency_type")));
                }
                versions.add(new Version(text(v, "id"), text(v, "project_id"), text(v, "version_number"),
                        "release".equals(text(v, "version_type")), text(v, "date_published"), text(file, "filename"),
                        text(file, "url"), text(file.getAsJsonObject("hashes"), "sha512"), file.get("size").getAsLong(),
                        strings(v.get("game_versions")), List.copyOf(dependencies)));
            }
            versions.sort(Comparator.comparing(Version::published).reversed());
            return List.copyOf(versions);
        });
    }

    private static JsonObject primary(JsonArray files) {
        for (JsonElement file : files) {
            if (file.getAsJsonObject().get("primary").getAsBoolean()) {
                return file.getAsJsonObject();
            }
        }
        return files.isEmpty() ? null : files.get(0).getAsJsonObject();
    }

    private interface Parser<T> {
        T parse();
    }

    private static <T> T parsing(Parser<T> parser) throws IOException {
        try {
            return parser.parse();
        } catch (RuntimeException e) {
            throw new IOException("Modrinth respondió algo inesperado", e);
        }
    }

    /** Los identificadores forman parte de la dirección. */
    private static String id(String value) throws IOException {
        if (value == null || !value.matches("[\\w!@$()`.+,\"\\-']{1,64}")) {
            throw new IOException("Identificador de Modrinth no válido: " + value);
        }
        return encode(value);
    }

    /** Modrinth antepone {@code LicenseRef-} a las que no están en la lista SPDX. */
    private static String license(String id) {
        if (id == null || id.isBlank()) {
            return "sin licencia indicada";
        }
        String name = id.startsWith("LicenseRef-") ? id.substring("LicenseRef-".length()).replace('-', ' ') : id;
        return name.isBlank() || name.equalsIgnoreCase("unknown") ? "sin licencia indicada"
                : name.toLowerCase(java.util.Locale.ROOT).startsWith("all rights reserved") ? "todos los derechos reservados"
                : name.equalsIgnoreCase("custom") ? "licencia propia" : name;
    }

    private static String text(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    private static List<String> strings(JsonElement element) {
        return element instanceof JsonArray array
                ? array.asList().stream().map(JsonElement::getAsString).collect(Collectors.toUnmodifiableList()) : List.of();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
