package kaldrun.launcher.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.net.Download;
import kaldrun.launcher.net.Downloader;
import kaldrun.launcher.net.Progress;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Descarga cualquier versión de Minecraft, Fabric si existe y Java desde sus orígenes oficiales a la carpeta aislada. El launcher no
 * incluye ni redistribuye archivos del juego.
 */
public final class GameInstaller {

    static final String MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String FABRIC_PROFILE = "https://meta.fabricmc.net/v2/versions/loader/%s/%s/profile/json";
    private static final String FABRIC_API =
            "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/%1$s/fabric-api-%1$s.jar";
    private static final String RESOURCES = "https://resources.download.minecraft.net/";

    private final AppPaths paths;
    private final Downloader downloader;
    private final JavaRuntimes runtimes;
    private final ClientMod clientMod;
    private final String fabricLoader;

    public GameInstaller(AppPaths paths, Downloader downloader, ClientMod clientMod, String fabricLoader) {
        this.paths = paths;
        this.downloader = downloader;
        this.runtimes = new JavaRuntimes(paths, downloader);
        this.clientMod = clientMod;
        this.fabricLoader = fabricLoader;
    }

    public JavaRuntimes runtimes() {
        return runtimes;
    }

    /**
     * Instala lo que falte.
     *
     * @param repair si es cierto vuelve a pedir los metadatos y comprueba el hash de cada archivo
     */
    public InstalledGame install(GameVersion version, boolean repair, Progress progress) throws IOException {
        progress.update("Consultando versiones", 0, 0);
        if (repair || !Files.exists(mojangJson(version))) {
            fetchMojangJson(version);
        }
        if (version.fabric() && (repair || !Files.exists(fabricJson(version)))) {
            fetchFabricJson(version);
        }
        JsonObject mojang = readJson(mojangJson(version));

        downloader.fetchAll(coreFiles(version), repair, "Descargando Minecraft " + version, progress);
        downloader.fetchAll(assets(mojang), repair, "Descargando recursos", progress);
        linkLegacyAssets(mojang, progress);
        runtimes.install(javaMajor(mojang), repair, progress);
        return describe(version);
    }

    /** Vacío si falta algún archivo. No usa la red, por lo que sirve sin conexión. */
    public Optional<InstalledGame> installed(GameVersion version) throws IOException {
        if (!Files.exists(mojangJson(version)) || version.fabric() && !Files.exists(fabricJson(version))) {
            return Optional.empty();
        }
        try {
            if (!runtimes.isInstalled(javaMajor(readJson(mojangJson(version))))) {
                return Optional.empty();
            }
            for (Download d : coreFiles(version)) {
                if (!Downloader.isPresent(d, false)) {
                    return Optional.empty();
                }
            }
            for (Download d : assets(readJson(mojangJson(version)))) {
                if (!Downloader.isPresent(d, false)) {
                    return Optional.empty();
                }
            }
            return Optional.of(describe(version));
        } catch (JsonParseException | IllegalStateException e) {
            return Optional.empty(); // metadatos dañados: la instalación los volverá a descargar
        }
    }

    /** Los que el cliente carga siempre en esa versión y ya están descargados. */
    public List<Path> ownMods(GameVersion version) throws IOException {
        return version.kaldrun() ? Stream.of(fabricApi(version), clientMod.jarFor(version)).filter(Files::exists).toList() : List.of();
    }

    /** Borra juego y runtimes y conserva los perfiles con sus mundos. */
    public DataCleaner.Report removeGameFiles() throws IOException {
        List<DataCleaner.Failure> failures = new ArrayList<>();
        for (Path part : List.of(versions(), libraries(), assetsRoot(), paths.game().resolve("natives"),
                paths.runtimes())) {
            failures.addAll(DataCleaner.deleteInside(paths, part).failures());
        }
        return new DataCleaner.Report(failures.isEmpty(), failures);
    }

    /** Bytes que ocupan juego y runtimes, sin contar los perfiles. */
    public long gameFilesSize() throws IOException {
        long total = 0;
        for (Path part : List.of(versions(), libraries(), assetsRoot(), paths.runtimes())) {
            if (Files.isDirectory(part)) {
                try (Stream<Path> files = Files.walk(part)) {
                    for (Path p : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                        total += Files.size(p);
                    }
                }
            }
        }
        return total;
    }

    /** Sólo los metadatos, sin descargar el juego. */
    void fetchMetadata(GameVersion version) throws IOException {
        fetchMojangJson(version);
        if (version.fabric()) {
            fetchFabricJson(version);
        }
    }

    private void fetchMojangJson(GameVersion version) throws IOException {
        JsonObject manifest = JsonParser.parseString(downloader.text(MANIFEST)).getAsJsonObject();
        for (JsonElement element : manifest.getAsJsonArray("versions")) {
            JsonObject entry = element.getAsJsonObject();
            if (entry.get("id").getAsString().equals(version.id())) {
                Download json = Download.sha1(entry.get("url").getAsString(), mojangJson(version),
                        entry.get("sha1").getAsString(), -1);
                downloader.fetchAll(List.of(json), true, "Consultando versiones", (s, d, t) -> { });
                return;
            }
        }
        throw new IOException("Mojang ya no publica la versión " + version);
    }

    /** Fabric no incluye el hash de todas sus bibliotecas: se completa con el que publica su Maven. */
    private void fetchFabricJson(GameVersion version) throws IOException {
        JsonObject profile = JsonParser.parseString(
                downloader.text(FABRIC_PROFILE.formatted(version.id(), fabricLoader))).getAsJsonObject();
        for (JsonElement element : profile.getAsJsonArray("libraries")) {
            JsonObject library = element.getAsJsonObject();
            if (!library.has("sha1")) {
                String url = library.get("url").getAsString()
                        + VersionFile.mavenPath(library.get("name").getAsString());
                library.addProperty("sha1", downloader.text(url + ".sha1").strip());
            }
        }
        JsonFiles.writeAtomically(fabricJson(version), profile.toString().getBytes(StandardCharsets.UTF_8));
    }

    private List<Download> coreFiles(GameVersion version) throws IOException {
        JsonObject mojang = readJson(mojangJson(version));
        List<Download> files = new ArrayList<>();
        files.add(file(mojang.getAsJsonObject("downloads").getAsJsonObject("client"), clientJar(version)));
        loggingFile(mojang).ifPresent(files::add);
        files.add(assetIndexFile(mojang));
        if (version.kaldrun()) {
            ClientMod.FabricApi api = ClientMod.fabricApi(version);
            files.add(Download.sha256(FABRIC_API.formatted(api.version()), fabricApi(version), api.sha256(), -1));
        }
        files.addAll(VersionFile.nativeLibraries(mojang, libraries()));
        classpathLibraries(version, mojang).forEach(l -> files.add(l.download()));
        return files;
    }

    private List<Download> assets(JsonObject mojang) throws IOException {
        List<Download> files = new ArrayList<>();
        JsonObject objects = readJson(assetIndexFile(mojang).target()).getAsJsonObject("objects");
        for (var entry : objects.entrySet()) {
            JsonObject object = entry.getValue().getAsJsonObject();
            String hash = object.get("hash").getAsString();
            String path = hash.substring(0, 2) + "/" + hash;
            files.add(Download.sha1(RESOURCES + path, AppPaths.inside(assetsRoot().resolve("objects"), path),
                    hash, object.get("size").getAsLong()));
        }
        return files;
    }

    InstalledGame describe(GameVersion version) throws IOException {
        JsonObject mojang = readJson(mojangJson(version));
        String mainClass = mojang.get("mainClass").getAsString();
        List<String> jvm = new ArrayList<>(VersionFile.arguments(mojang, "jvm"));
        List<String> game = new ArrayList<>(VersionFile.arguments(mojang, "game"));
        if (version.fabric()) {
            JsonObject fabric = readJson(fabricJson(version));
            mainClass = fabric.get("mainClass").getAsString();
            jvm.addAll(VersionFile.arguments(fabric, "jvm"));
            game.addAll(VersionFile.arguments(fabric, "game"));
        }

        List<Path> classpath = new ArrayList<>();
        classpathLibraries(version, mojang).forEach(l -> classpath.add(l.download().target()));
        classpath.add(clientJar(version));

        Optional<Download> logging = loggingFile(mojang);
        String loggingArgument = logging.isEmpty() ? null : mojang.getAsJsonObject("logging")
                .getAsJsonObject("client").get("argument").getAsString()
                .replace("${path}", logging.get().target().toString());

        return new InstalledGame(version, runtimes.executable(javaMajor(mojang)), mainClass,
                List.copyOf(classpath),
                version.kaldrun() ? List.of(fabricApi(version), clientMod.jarFor(version)) : List.of(),
                VersionFile.nativeLibraries(mojang, libraries()).stream().map(Download::target).toList(),
                List.copyOf(jvm), List.copyOf(game),
                mojang.getAsJsonObject("assetIndex").get("id").getAsString(),
                legacyAssets(mojang).orElse(null), "pre-1.6".equals(mojang.get("assets").getAsString()),
                loggingArgument);
    }

    /** Java que pide Mojang. Java 16 ya no se mantiene y Minecraft 1.17 funciona con 17. */
    private static int javaMajor(JsonObject mojang) {
        int major = mojang.has("javaVersion")
                ? mojang.getAsJsonObject("javaVersion").get("majorVersion").getAsInt() : 8;
        return major == 16 ? 17 : major;
    }

    /** Hasta 1.7.2 el juego busca los recursos por su nombre y no por su hash. */
    private Optional<Path> legacyAssets(JsonObject mojang) {
        String id = mojang.get("assets").getAsString();
        return "legacy".equals(id) || "pre-1.6".equals(id)
                ? Optional.of(assetsRoot().resolve("virtual").resolve(id)) : Optional.empty();
    }

    private void linkLegacyAssets(JsonObject mojang, Progress progress) throws IOException {
        Optional<Path> target = legacyAssets(mojang);
        if (target.isEmpty()) {
            return;
        }
        progress.update("Preparando recursos", 0, 0);
        JsonObject objects = readJson(assetIndexFile(mojang).target()).getAsJsonObject("objects");
        for (var entry : objects.entrySet()) {
            String hash = entry.getValue().getAsJsonObject().get("hash").getAsString();
            Path file = AppPaths.inside(target.get(), entry.getKey());
            Files.createDirectories(file.getParent());
            Files.copy(assetsRoot().resolve("objects").resolve(hash.substring(0, 2)).resolve(hash), file,
                    StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private List<VersionFile.Library> classpathLibraries(GameVersion version, JsonObject mojang) throws IOException {
        List<VersionFile.Library> own = VersionFile.mojangLibraries(mojang, libraries());
        return !version.fabric() ? own : VersionFile.merge(own, VersionFile.fabricLibraries(readJson(fabricJson(version)), libraries()));
    }

    private Download assetIndexFile(JsonObject mojang) {
        JsonObject index = mojang.getAsJsonObject("assetIndex");
        return file(index, AppPaths.inside(assetsRoot().resolve("indexes"), index.get("id").getAsString() + ".json"));
    }

    /** Configuración de registro de Mojang; corrige Log4Shell en las versiones afectadas. */
    private Optional<Download> loggingFile(JsonObject mojang) {
        if (!mojang.has("logging")) {
            return Optional.empty();
        }
        JsonObject file = mojang.getAsJsonObject("logging").getAsJsonObject("client").getAsJsonObject("file");
        return Optional.of(file(file, AppPaths.inside(assetsRoot().resolve("log_configs"), file.get("id").getAsString())));
    }

    private static Download file(JsonObject source, Path target) {
        return Download.sha1(source.get("url").getAsString(), target,
                source.get("sha1").getAsString(), source.get("size").getAsLong());
    }

    private static JsonObject readJson(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    Path assetsRoot() {
        return paths.game().resolve("assets");
    }

    private Path libraries() {
        return paths.game().resolve("libraries");
    }

    private Path versions() {
        return paths.game().resolve("versions");
    }

    private Path mojangJson(GameVersion v) {
        return versions().resolve(v.id()).resolve(v.id() + ".json");
    }

    private Path fabricJson(GameVersion v) {
        return versions().resolve(v.id()).resolve("fabric-loader-" + fabricLoader + ".json");
    }

    private Path clientJar(GameVersion v) {
        return versions().resolve(v.id()).resolve(v.id() + ".jar");
    }

    private Path fabricApi(GameVersion v) {
        return versions().resolve(v.id()).resolve("fabric-api-" + ClientMod.fabricApi(v).version() + ".jar");
    }
}
