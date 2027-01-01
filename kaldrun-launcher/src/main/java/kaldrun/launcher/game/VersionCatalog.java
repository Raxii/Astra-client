package kaldrun.launcher.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.net.Downloader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Todas las versiones oficiales, guardadas en caché para poder consultarlas sin conexión. */
public final class VersionCatalog {

    public static final String DEFAULT_VERSION = "1.21.1";

    /**
     * Más usadas según bStats (servidores, 2027-01-01) y las dos compatibles con el mod. bStats registra
     * 1.8.8 porque es la última versión de servidor de esa rama; los jugadores usan 1.8.9.
     */
    private static final List<String> FEATURED = List.of("26.3", "1.21.11", "26.2", "26.4.1", "26.1.2",
            "1.21.4", "1.8.9", "1.21.1", "1.20.1", "1.12.2");

    private static final String FABRIC_GAMES = "https://meta.fabricmc.net/v2/versions/game";

    private record Document(int format, List<GameVersion> versions) {
    }

    private final Path file;
    private final Downloader downloader;
    private volatile List<GameVersion> versions;

    public VersionCatalog(AppPaths paths, Downloader downloader) throws IOException {
        this.file = paths.root().resolve("cache").resolve("versions.json");
        this.downloader = downloader;
        this.versions = JsonFiles.read(file, Document.class).map(Document::versions)
                .filter(list -> !list.isEmpty())
                .orElse(List.of(new GameVersion("1.21.1", "2024-08-08", true),
                        new GameVersion("1.20.1", "2023-06-12", true)));
    }

    /** Actualiza la lista desde Mojang y Fabric. */
    public void refresh() throws IOException {
        Set<String> fabric = new HashSet<>();
        for (JsonElement e : JsonParser.parseString(downloader.text(FABRIC_GAMES)).getAsJsonArray()) {
            fabric.add(e.getAsJsonObject().get("version").getAsString());
        }
        List<GameVersion> fresh = new ArrayList<>();
        for (JsonElement e : JsonParser.parseString(downloader.text(GameInstaller.MANIFEST)).getAsJsonObject()
                .getAsJsonArray("versions")) {
            JsonObject version = e.getAsJsonObject();
            if ("release".equals(version.get("type").getAsString())) {
                String id = version.get("id").getAsString();
                fresh.add(new GameVersion(id, version.get("releaseTime").getAsString().substring(0, 10),
                        fabric.contains(id)));
            }
        }
        versions = List.copyOf(fresh);
        JsonFiles.write(file, new Document(1, versions));
    }

    /** De la más reciente a la más antigua. */
    public List<GameVersion> all() {
        return versions;
    }

    public List<GameVersion> featured() {
        return FEATURED.stream().map(this::find).flatMap(Optional::stream).toList();
    }

    public Optional<GameVersion> find(String id) {
        return versions.stream().filter(v -> v.id().equals(id)).findFirst();
    }
}
