package kaldrun.launcher.profile;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.game.VersionCatalog;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Perfiles guardados en {@code config/profiles.json}. Siempre existe al menos uno. */
public final class ProfileStore {

    /** Formato del archivo. {@code format} permitirá migrar configuraciones antiguas. */
    private record Document(int format, String selected, List<Profile> profiles) {
    }

    private final AppPaths paths;
    private final List<Profile> profiles = new ArrayList<>();
    private final int modernMemory;
    private final int oldMemory;
    private String selected;

    /**
     * @param modernMemory memoria inicial de los perfiles con Minecraft 1.13 o posterior
     * @param oldMemory    la de los anteriores
     */
    public ProfileStore(AppPaths paths, int modernMemory, int oldMemory) throws IOException {
        this.paths = paths;
        this.modernMemory = modernMemory;
        this.oldMemory = oldMemory;
        JsonFiles.read(paths.config().resolve("profiles.json"), Document.class).ifPresent(d -> {
            if (d.profiles() != null) {
                profiles.addAll(d.profiles());
            }
            selected = d.selected();
        });
        if (profiles.isEmpty()) {
            profiles.add(new Profile(newId(), "Principal", VersionCatalog.DEFAULT_VERSION, modernMemory));
        }
    }

    public synchronized List<Profile> all() {
        return List.copyOf(profiles);
    }

    public synchronized Profile selected() {
        return profiles.stream().filter(p -> p.id().equals(selected)).findFirst().orElse(profiles.getFirst());
    }

    public synchronized void select(String id) throws IOException {
        selected = id;
        save();
    }

    /** Activa un perfil de esa versión: el actual, otro que ya exista o uno nuevo. */
    public synchronized Profile useVersion(GameVersion version) throws IOException {
        if (selected().minecraftVersion().equals(version.id())) {
            return selected();
        }
        for (Profile profile : profiles) {
            if (profile.minecraftVersion().equals(version.id())) {
                select(profile.id());
                return profile;
            }
        }
        return create("Minecraft " + version.id(), version);
    }

    public synchronized Profile create(String name, GameVersion version) throws IOException {
        Profile profile = new Profile(newId(), name, version.id(), version.modern() ? modernMemory : oldMemory);
        profiles.add(profile);
        selected = profile.id();
        save();
        return profile;
    }

    public synchronized void update(Profile profile) throws IOException {
        profiles.replaceAll(p -> p.id().equals(profile.id()) ? profile : p);
        save();
    }

    /** Elimina el perfil y su carpeta. Si algún archivo está bloqueado, el perfil se conserva. */
    public synchronized DataCleaner.Report delete(String id) throws IOException {
        if (profiles.size() == 1) {
            throw new IOException("Debe quedar al menos un perfil");
        }
        DataCleaner.Report report = DataCleaner.deleteInside(paths, paths.profile(id));
        if (report.complete()) {
            profiles.removeIf(p -> p.id().equals(id));
            save();
        }
        return report;
    }

    private void save() throws IOException {
        JsonFiles.write(paths.config().resolve("profiles.json"), new Document(1, selected().id(), all()));
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
