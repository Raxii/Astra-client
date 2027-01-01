package kaldrun.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.net.Download;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Modpack en el formato {@code .mrpack} de Modrinth. Sólo admite los de Fabric. */
record Modpack(Path file, String minecraft, List<PackFile> files) {

    private static final long MAX_OVERRIDES = 1024L * 1024 * 1024;
    private static final int MAX_INDEX = 8 * 1024 * 1024;
    /** Únicas carpetas en las que un modpack puede poner archivos descargados. */
    private static final Set<String> FOLDERS = Set.of("mods", "resourcepacks", "shaderpacks", "config", "datapacks");
    /** Nunca se copian: contienen programas que Windows podría ejecutar. */
    private static final String EXECUTABLE = "(?i).*\\.(exe|bat|cmd|com|scr|ps1|vbs|js|msi|lnk|dll)";

    record PackFile(String path, String url, String sha512, long size) {
    }

    static Modpack read(Path mrpack) throws IOException {
        try (ZipFile zip = new ZipFile(mrpack.toFile())) {
            ZipEntry entry = zip.getEntry("modrinth.index.json");
            if (entry == null) {
                throw new IOException("No es un modpack de Modrinth.");
            }
            JsonObject index;
            try (InputStream in = zip.getInputStream(entry)) {
                index = JsonParser.parseString(new String(in.readNBytes(MAX_INDEX), StandardCharsets.UTF_8)).getAsJsonObject();
            }
            if (index.get("formatVersion").getAsInt() != 1 || !"minecraft".equals(index.get("game").getAsString())) {
                throw new IOException("El formato del modpack no se reconoce.");
            }
            JsonObject dependencies = index.getAsJsonObject("dependencies");
            if (!dependencies.has("fabric-loader")) {
                throw new IOException("El modpack no es para Fabric.");
            }
            List<PackFile> files = new ArrayList<>();
            for (JsonElement element : index.getAsJsonArray("files")) {
                JsonObject file = element.getAsJsonObject();
                if (file.get("env") instanceof JsonObject env && env.has("client")
                        && "unsupported".equals(env.get("client").getAsString())) {
                    continue; // sólo para servidores
                }
                JsonArray downloads = file.getAsJsonArray("downloads");
                files.add(new PackFile(checked(file.get("path").getAsString()), downloads.get(0).getAsString(),
                        file.getAsJsonObject("hashes").get("sha512").getAsString(), file.get("fileSize").getAsLong()));
            }
            return new Modpack(mrpack, GameVersion.requireValidId(dependencies.get("minecraft").getAsString()), List.copyOf(files));
        } catch (RuntimeException e) {
            throw new IOException("El índice del modpack está dañado o no es válido.", e);
        }
    }

    private static String checked(String path) {
        String clean = path.replace('\\', '/');
        int slash = clean.indexOf('/');
        if (slash < 0 || !FOLDERS.contains(clean.substring(0, slash)) || clean.matches(EXECUTABLE)) {
            throw new IllegalArgumentException("Ruta no permitida en el modpack: " + path);
        }
        AppPaths.inside(Path.of("perfil").toAbsolutePath(), clean);
        return clean;
    }

    List<Download> downloads(Path folder) {
        return files.stream().map(f -> Download.sha512(f.url(), AppPaths.inside(folder, f.path()), f.sha512(), f.size())).toList();
    }

    /** Copia la configuración del modpack. Si el jugador ya tiene opciones del juego, se respetan. */
    void extractOverrides(Path profile) throws IOException {
        long total = 0;
        try (ZipFile zip = new ZipFile(file.toFile())) {
            for (String prefix : List.of("overrides/", "client-overrides/")) {
                for (ZipEntry entry : Collections.list(zip.entries())) {
                    if (entry.isDirectory() || !entry.getName().startsWith(prefix)) {
                        continue;
                    }
                    String relative = entry.getName().substring(prefix.length());
                    Path target = AppPaths.inside(profile, relative);
                    if (relative.matches(EXECUTABLE) || relative.startsWith("kaldrun/")
                            || relative.equals("options.txt") && Files.exists(target)) {
                        continue;
                    }
                    Files.createDirectories(target.getParent());
                    try (InputStream in = zip.getInputStream(entry); var out = Files.newOutputStream(target)) {
                        byte[] buffer = new byte[64 * 1024];
                        for (int n; (n = in.read(buffer)) > 0; ) {
                            total += n;
                            if (total > MAX_OVERRIDES) {
                                throw new IOException("El modpack es demasiado grande.");
                            }
                            out.write(buffer, 0, n);
                        }
                    }
                }
            }
        }
    }
}
