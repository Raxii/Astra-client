package kaldrun.launcher.performance;

import kaldrun.launcher.content.ContentLibrary;
import kaldrun.launcher.content.ContentType;
import kaldrun.launcher.content.ModFile;
import kaldrun.launcher.content.Modrinth;
import kaldrun.launcher.content.Resolver;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.game.ClientMod;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.net.Download;
import kaldrun.launcher.net.Downloader;
import kaldrun.launcher.net.Progress;
import kaldrun.launcher.profile.Profile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Instala, actualiza y carga los mods de optimización de cada perfil. Nunca cambia nada por su cuenta después de la
 * primera instalación: las actualizaciones las acepta el jugador y se pueden deshacer.
 */
public final class PerformanceEngine implements ContentLibrary.Provided {

    private static final Logger LOG = Logger.getLogger("kaldrun.performance");

    /**
     * Mods con los que se abrirá el juego.
     *
     * @param notes motivos por los que alguno no se carga
     */
    public record Loadout(List<Path> jars, List<String> notes) {
    }

    /** @param changes vacío si ya está todo al día */
    public record Update(ModSet next, List<String> changes) {
    }

    /** Los archivos que AZKERON carga siempre en una versión. */
    public interface OwnMods {
        List<Path> find(GameVersion version) throws IOException;
    }

    private final AppPaths paths;
    private final Downloader downloader;
    private final Modrinth modrinth;
    private final String loaderVersion;
    private final OwnMods ownMods;
    private final BooleanSupplier gameRunning;

    /** @param ownMods archivos ya descargados que AZKERON carga siempre en esa versión */
    public PerformanceEngine(AppPaths paths, Downloader downloader, Modrinth modrinth, String loaderVersion,
                             OwnMods ownMods, BooleanSupplier gameRunning) {
        this.paths = paths;
        this.downloader = downloader;
        this.modrinth = modrinth;
        this.loaderVersion = loaderVersion;
        this.ownMods = ownMods;
        this.gameRunning = gameRunning;
    }

    public PerformanceState state(Profile profile) throws IOException {
        return JsonFiles.read(stateFile(profile.id()), PerformanceState.class).orElse(PerformanceState.DEFAULT);
    }

    private void save(Profile profile, PerformanceState state) throws IOException {
        if (gameRunning.getAsBoolean()) {
            throw new IOException("Cierra Minecraft antes de cambiar las optimizaciones.");
        }
        JsonFiles.write(stateFile(profile.id()), state);
    }

    public void setEnabled(Profile profile, boolean enabled) throws IOException {
        PerformanceState state = state(profile);
        save(profile, state.with(enabled, state.beta()));
    }

    /** Se aplica en la siguiente búsqueda de versiones. */
    public void setBeta(Profile profile, boolean beta) throws IOException {
        PerformanceState state = state(profile);
        save(profile, state.with(state.enabled(), beta));
    }

    /** Activa o quita un mod. Uno que no estuviera en el conjunto exige llamar después a {@link #check}. */
    public void use(Profile profile, PerformanceMod mod, boolean use) throws IOException {
        save(profile, state(profile).with(mod, use));
    }

    /** Busca las versiones más recientes que funcionan juntas. No cambia nada. */
    public Update check(Profile profile, GameVersion version) throws IOException {
        PerformanceState state = state(profile);
        List<PerformanceMod> wanted = PerformanceMod.ALL.stream().filter(m -> m.recommended() || state.uses(m)).toList();
        Resolver resolver = new Resolver(p -> modrinth.versions(p, ContentType.MOD, version.id()), state.beta(),
                version.kaldrun() ? Set.of(PerformanceMod.FABRIC_API) : Set.of());
        List<String> missing = new ArrayList<>();
        for (PerformanceMod mod : wanted) {
            if (!resolver.add(mod.project(), null)) {
                missing.add(mod.name());
                continue;
            }
            for (String library : mod.undeclared()) {
                resolver.add(library, null);
            }
        }
        ModSet next = new ModSet(1, version.id(), Instant.now().toString(),
                resolver.chosen().stream().map(v -> entry(v, resolver)).toList(), List.copyOf(missing));
        return new Update(next, changes(state.current(), next));
    }

    private static ModSet.Entry entry(Modrinth.Version version, Resolver resolver) {
        PerformanceMod mod = PerformanceMod.ALL.stream().filter(m -> m.project().equals(version.project())).findFirst().orElse(null);
        String library = version.project().equals(PerformanceMod.FABRIC_API) ? "Fabric API"
                : version.file().replaceFirst("[-_+]?v?[0-9].*$", "").replaceFirst("\\.jar$", "");
        return new ModSet.Entry(version.project(), mod == null ? library : mod.name(), version.id(), version.number(),
                version.stable(), version.file(), version.url(), version.sha512(), version.size(), mod == null,
                Stream.concat(version.dependencies().stream().filter(d -> "required".equals(d.type())).map(Modrinth.Dependency::project),
                        mod == null ? Stream.empty() : mod.undeclared().stream())
                        .filter(p -> p != null && resolver.has(p)).distinct().toList());
    }

    /** Archivos que necesita, para descargarlos mostrando el progreso antes de {@link #apply}. */
    public List<Download> downloads(Update update) {
        return files(update.next());
    }

    public void apply(Profile profile, Update update, Progress progress) throws IOException {
        download(update.next(), false, progress);
        PerformanceState state = state(profile);
        save(profile, state.with(update.next(), update.changes()));
        removeUnused();
    }

    /** Vuelve al conjunto anterior. El actual queda guardado, así que también se puede deshacer. */
    public void rollback(Profile profile, Progress progress) throws IOException {
        PerformanceState state = state(profile);
        if (state.previous() == null) {
            throw new IOException("No hay una versión anterior guardada.");
        }
        download(state.previous(), false, progress);
        save(profile, state.with(state.previous(), changes(state.current(), state.previous())));
    }

    /**
     * Deja listos los mods del perfil, instalándolos la primera vez. Si no hay conexión el juego se abre sin ellos.
     *
     * @param repair si se vuelve a comprobar el hash de cada archivo
     */
    public Loadout prepare(Profile profile, GameVersion version, boolean repair, Progress progress)
            throws IOException {
        PerformanceState state = state(profile);
        if (!version.fabric() || !state.enabled()) {
            return new Loadout(List.of(), List.of());
        }
        try {
            if (state.current() == null || !state.current().minecraft().equals(version.id())) {
                progress.update("Buscando optimizaciones", 0, 0);
                apply(profile, check(profile, version), progress);
                state = state(profile);
            } else {
                download(state.current(), repair, progress);
            }
        } catch (java.io.InterruptedIOException e) {
            throw e;
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Optimizaciones no disponibles", e);
            return new Loadout(List.of(), List.of("No se pudieron descargar las optimizaciones: " + e.getMessage()));
        }
        return select(state, version, userMods(profile));
    }

    /** Descarta lo que Fabric rechazaría: abrir sin un mod es mejor que no abrir. */
    private Loadout select(PerformanceState state, GameVersion version, List<ModFile> user) throws IOException {
        List<String> notes = new ArrayList<>();
        Map<String, String> installed = new HashMap<>();
        user.forEach(m -> m.collect(installed));
        Set<String> userIds = Set.copyOf(installed.keySet());
        base(version).forEach(installed::putIfAbsent);
        Map<ModSet.Entry, ModFile> selected = new LinkedHashMap<>();
        for (ModSet.Entry entry : active(state)) {
            ModFile mod = ModFile.read(jar(entry));
            if (userIds.contains(mod.id())) {
                if (!entry.library()) {
                    notes.add(entry.name() + ": se usa el que has puesto en la carpeta mods");
                }
            } else {
                selected.put(entry, mod);
            }
        }
        for (boolean changed = true; changed; ) {
            Map<String, String> loaded = new HashMap<>(installed);
            selected.values().forEach(m -> m.collect(loaded));
            List<ModFile> all = new ArrayList<>(user);
            all.addAll(selected.values());
            changed = false;
            for (ModFile mod : all) {
                String problem = mod.problem(loaded);
                // Si el conflicto es entre un mod del jugador y uno nuestro, se retira el nuestro.
                ModFile dropped = problem == null ? null : selected.containsValue(mod) ? mod : culprit(mod, loaded, selected);
                if (dropped != null) {
                    notes.add(problem);
                    selected.values().remove(dropped);
                    changed = true;
                    break;
                }
                if (problem != null && !notes.contains(problem)) {
                    notes.add(problem); // entre mods del jugador: no podemos decidir por él
                }
            }
        }
        return new Loadout(selected.keySet().stream().map(this::jar).toList(), List.copyOf(notes));
    }

    @Override
    public Map<String, String> base(GameVersion version) throws IOException {
        Map<String, String> base = new HashMap<>();
        base.put("minecraft", version.id());
        base.put("fabricloader", loaderVersion);
        for (Path jar : ownMods.find(version)) {
            ModFile.read(jar).collect(base);
        }
        if (version.kaldrun()) {
            base.putIfAbsent("fabric-api", ClientMod.fabricApiVersion(version)); // todavía sin descargar
        }
        return base;
    }

    @Override
    public Set<String> projects(Profile profile, GameVersion version) throws IOException {
        Set<String> projects = new HashSet<>();
        if (version.kaldrun()) {
            projects.add(PerformanceMod.FABRIC_API);
        }
        PerformanceState state = state(profile);
        if (state.enabled()) {
            // Las bibliotecas no: desaparecerían al quitar el mod de rendimiento que las trajo.
            active(state).stream().filter(e -> !e.library()).map(ModSet.Entry::project).forEach(projects::add);
        }
        return projects;
    }

    @Override
    public List<ModFile> mods(Profile profile, GameVersion version) throws IOException {
        List<ModFile> mods = new ArrayList<>();
        PerformanceState state = state(profile);
        if (state.enabled()) {
            for (ModSet.Entry entry : active(state)) {
                if (!entry.library() && Files.exists(jar(entry))) {
                    mods.add(ModFile.read(jar(entry)));
                }
            }
        }
        return mods;
    }

    private static ModFile culprit(ModFile user, Map<String, String> loaded, Map<ModSet.Entry, ModFile> selected) {
        for (ModFile candidate : selected.values()) {
            Map<String, String> without = new HashMap<>();
            candidate.collect(without);
            Map<String, String> rest = new HashMap<>(loaded);
            rest.keySet().removeAll(without.keySet());
            if (user.problem(rest) == null) {
                return candidate;
            }
        }
        return null;
    }

    /** Los que el jugador quiere y pueden funcionar sin los que ha quitado, con sus bibliotecas. */
    static List<ModSet.Entry> active(PerformanceState state) {
        if (state.current() == null) {
            return List.of();
        }
        Map<String, ModSet.Entry> all = new LinkedHashMap<>();
        state.current().entries().forEach(e -> all.put(e.project(), e));
        Set<String> removed = new HashSet<>();
        for (PerformanceMod mod : PerformanceMod.ALL) {
            if (!state.uses(mod)) {
                removed.add(mod.project());
            }
        }
        while (all.values().stream().anyMatch(e -> !removed.contains(e.project())
                && e.requires().stream().anyMatch(removed::contains) && removed.add(e.project()))) {
            // repite hasta que ninguno dependa de otro retirado
        }
        Set<String> needed = new HashSet<>();
        for (boolean grew = true; grew; ) {
            grew = false;
            for (ModSet.Entry entry : all.values()) {
                if (!removed.contains(entry.project()) && (!entry.library() || needed.contains(entry.project()))) {
                    grew |= needed.addAll(entry.requires());
                }
            }
        }
        return all.values().stream().filter(e -> !removed.contains(e.project()))
                .filter(e -> !e.library() || needed.contains(e.project())).toList();
    }

    /** Mods de Fabric que el jugador ha copiado en su perfil. */
    private List<ModFile> userMods(Profile profile) throws IOException {
        Path folder = paths.profile(profile.id()).resolve("mods");
        List<ModFile> mods = new ArrayList<>();
        if (Files.isDirectory(folder)) {
            try (Stream<Path> files = Files.list(folder)) {
                for (Path jar : files.filter(f -> f.toString().endsWith(".jar")).sorted().toList()) {
                    try {
                        mods.add(ModFile.read(jar));
                    } catch (IOException e) {
                        LOG.log(Level.INFO, "Se ignora " + jar.getFileName(), e);
                    }
                }
            }
        }
        return mods;
    }

    static List<String> changes(ModSet before, ModSet after) {
        List<String> changes = new ArrayList<>();
        for (ModSet.Entry entry : after.entries()) {
            ModSet.Entry old = before == null ? null : before.find(entry.project()).orElse(null);
            if (old == null) {
                changes.add("+ " + entry.name() + " " + entry.version());
            } else if (!old.versionId().equals(entry.versionId())) {
                changes.add(entry.name() + " " + old.version() + " → " + entry.version());
            }
        }
        if (before != null) {
            before.entries().stream().filter(e -> after.find(e.project()).isEmpty())
                    .forEach(e -> changes.add("− " + e.name() + " " + e.version()));
        }
        return List.copyOf(changes);
    }

    private List<Download> files(ModSet set) {
        List<Download> files = new ArrayList<>();
        for (ModSet.Entry entry : set.entries()) {
            files.add(Download.sha512(entry.url(), jar(entry), entry.sha512(), entry.size()));
        }
        return files;
    }

    private void download(ModSet set, boolean verify, Progress progress) throws IOException {
        downloader.fetchAll(files(set), verify, "Descargando optimizaciones", progress);
    }

    private Path jar(ModSet.Entry entry) {
        return AppPaths.inside(AppPaths.inside(mods(), entry.versionId()), entry.file());
    }

    /** Borra los archivos que ya no usa ningún perfil, ni ahora ni para volver atrás. */
    public void removeUnused() throws IOException {
        Set<String> used = new HashSet<>();
        Path profiles = paths.game().resolve("profiles");
        if (Files.isDirectory(profiles)) {
            try (Stream<Path> folders = Files.list(profiles)) {
                for (Path folder : folders.filter(Files::isDirectory).toList()) {
                    JsonFiles.read(stateFile(folder.getFileName().toString()), PerformanceState.class).ifPresent(s -> Stream.of(s.current(), s.previous())
                            .filter(java.util.Objects::nonNull).flatMap(m -> m.entries().stream())
                            .forEach(e -> used.add(e.versionId())));
                }
            }
        }
        if (Files.isDirectory(mods())) {
            try (Stream<Path> folders = Files.list(mods())) {
                for (Path folder : folders.filter(f -> !used.contains(f.getFileName().toString())).toList()) {
                    DataCleaner.deleteInside(paths, folder);
                }
            }
        }
    }

    private Path mods() {
        return paths.game().resolve("performance");
    }

    private Path stateFile(String profileId) {
        return paths.profile(profileId).resolve("kaldrun").resolve("performance.json");
    }
}
