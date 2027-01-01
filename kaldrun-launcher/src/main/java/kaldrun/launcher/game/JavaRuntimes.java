package kaldrun.launcher.game;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.net.Download;
import kaldrun.launcher.net.Downloader;
import kaldrun.launcher.net.Progress;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Runtimes Eclipse Temurin propios y aislados. No toca el Java instalado en el sistema. */
public final class JavaRuntimes {

    private static final String API = "https://api.adoptium.net/v3/assets/latest/%d/hotspot"
            + "?architecture=x64&image_type=jre&os=windows&vendor=eclipse";

    /** Versiones de Java que puede pedir Minecraft; sólo para mostrar su estado. */
    public static final List<Integer> MANAGED = List.of(8, 17, 21, 25);

    private final AppPaths paths;
    private final Downloader downloader;

    JavaRuntimes(AppPaths paths, Downloader downloader) {
        this.paths = paths;
        this.downloader = downloader;
    }

    public Path executable(int major) {
        return directory(major).resolve("bin").resolve("javaw.exe");
    }

    public boolean isInstalled(int major) {
        return Files.isRegularFile(executable(major)) && Files.isRegularFile(marker(major));
    }

    void install(int major, boolean force, Progress progress) throws IOException {
        if (isInstalled(major) && !force) {
            return;
        }
        String stage = "Descargando Java " + major;
        progress.update(stage, 0, 0);
        JsonObject asset = JsonParser.parseString(downloader.text(API.formatted(major)))
                .getAsJsonArray().get(0).getAsJsonObject();
        JsonObject pack = asset.getAsJsonObject("binary").getAsJsonObject("package");
        Path zip = paths.temp().resolve("java-" + major + ".zip");
        try {
            downloader.fetchAll(List.of(Download.sha256(pack.get("link").getAsString(), zip,
                    pack.get("checksum").getAsString(), pack.get("size").getAsLong())), true, stage, progress);
            progress.update("Instalando Java " + major, 0, 0);
            // Sin carpeta intermedia: al renombrarla, el antivirus puede tener abierto algún ejecutable.
            remove(directory(major));
            extract(zip, directory(major));
            Files.writeString(marker(major), asset.get("release_name").getAsString());
        } finally {
            Files.deleteIfExists(zip);
        }
    }

    /** Se escribe al terminar de extraer; sin ella el runtime se considera incompleto. */
    private Path marker(int major) {
        return directory(major).resolve(".kaldrun-complete");
    }

    private Path directory(int major) {
        return paths.runtimes().resolve("java-" + major);
    }

    private void remove(Path directory) throws IOException {
        DataCleaner.Report report = DataCleaner.deleteInside(paths, directory);
        if (!report.complete()) {
            throw new IOException("No se pudo reemplazar " + report.failures().getFirst().path()
                    + ". Cierra Minecraft e inténtalo de nuevo.");
        }
    }

    /** Extrae sin la carpeta raíz del ZIP y rechaza entradas que salgan del destino. */
    static void extract(Path zip, Path target) throws IOException {
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
                int slash = entry.getName().indexOf('/');
                String relative = entry.getName().substring(slash + 1);
                if (relative.isEmpty()) {
                    continue;
                }
                Path file;
                try {
                    file = AppPaths.inside(target, relative);
                } catch (IllegalArgumentException e) {
                    throw new IOException("El ZIP contiene una ruta no permitida: " + entry.getName(), e);
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(file);
                } else {
                    Files.createDirectories(file.getParent());
                    Files.copy(in, file);
                }
            }
        }
    }
}
