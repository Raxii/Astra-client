package kaldrun.launcher.content;

import kaldrun.launcher.content.Modrinth.Dependency;
import kaldrun.launcher.content.Modrinth.Project;
import kaldrun.launcher.content.Modrinth.Version;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.net.Download;
import kaldrun.launcher.profile.GameOptions;
import kaldrun.launcher.profile.Profile;
import kaldrun.launcher.profile.ProfileStore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

/**
 * Mods, paquetes de recursos y shaders de cada perfil. Todo queda dentro de la carpeta del perfil, sin tocar los
 * demás, y se puede usar sin conexión. Los archivos se guardan tal como los publicó su autor.
 */
public final class ContentLibrary {

    private static final String DISABLED = ".disabled";
    private static final int MAX_RESTORE_POINTS = 5;

    /**
     * Contenido instalado desde Modrinth.
     *
     * @param automatic si se instaló porque otro lo necesitaba
     * @param requires  proyectos que necesita
     */
    public record Item(String project, String slug, ContentType type, String title, String author, String license,
                       String icon, String versionId, String version, String published, String file, String sha512,
                       long size, boolean automatic, List<String> requires) {

        public String page() {
            return "https://modrinth.com/" + type.id + "/" + slug;
        }
    }

    /**
     * @param pack      modpack del que procede el perfil, o nulo
     * @param packFiles archivos que puso ese modpack, relativos al perfil
     */
    private record Document(int format, List<Item> items, Item pack, List<String> packFiles) {

        static final Document EMPTY = new Document(1, List.of(), null, List.of());

        Document {
            items = items == null ? List.of() : List.copyOf(items);
            packFiles = packFiles == null ? List.of() : List.copyOf(packFiles);
        }
    }

    /** Archivo presente en el perfil. @param item nulo si lo añadió el jugador por su cuenta o venía en un modpack */
    public record Entry(ContentType type, Path file, String name, boolean enabled, Item item) {
    }

    private record Piece(Item item, String url) {
    }

    /**
     * Lo que se va a instalar, para que el jugador lo confirme antes.
     *
     * @param notes    avisos
     * @param optional otros proyectos que el autor recomienda
     */
    public record Plan(Profile profile, GameVersion version, String title, List<Item> items, List<Item> replaced,
                       List<String> optional, List<String> notes, List<String> urls) {

        public long size() {
            return items.stream().mapToLong(Item::size).sum();
        }
    }

    public record Update(Item item, Version next) {
    }

    /** @param label lo que se iba a hacer cuando se creó */
    public record RestorePoint(String id, String date, String label) {
    }

    private record Saved(String date, String label, Document library, List<String> files, List<String> resourcePacks) {
    }

    /** Lo que aporta el motor de rendimiento, que no se debe instalar por duplicado. */
    public interface Provided {
        Set<String> projects(Profile profile, GameVersion version) throws IOException;

        /** Minecraft, Fabric y lo que AZKERON carga siempre: versión por identificador de Fabric. */
        Map<String, String> base(GameVersion version) throws IOException;

        /** Mods de rendimiento que se cargarán en el perfil. */
        List<ModFile> mods(Profile profile, GameVersion version) throws IOException;
    }

    private final AppPaths paths;
    private final Modrinth modrinth;
    private final ProfileStore profiles;
    private final Provided provided;
    private final BooleanSupplier gameRunning;

    public ContentLibrary(AppPaths paths, Modrinth modrinth, ProfileStore profiles, Provided provided,
                          BooleanSupplier gameRunning) {
        this.paths = paths;
        this.modrinth = modrinth;
        this.profiles = profiles;
        this.provided = provided;
        this.gameRunning = gameRunning;
    }

    // --- Consulta

    public synchronized List<Entry> entries(Profile profile, GameVersion version, ContentType type) throws IOException {
        Path folder = folder(profile, type);
        List<Entry> entries = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return entries;
        }
        Document document = document(profile);
        List<String> active = type == ContentType.RESOURCE_PACK ? activePacks(profile)
                : type == ContentType.SHADER ? activeShader(profile).map(List::of).orElse(List.of()) : List.of();
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.sorted(Comparator.comparing(f -> f.getFileName().toString().toLowerCase(java.util.Locale.ROOT))).toList()) {
                String name = file.getFileName().toString();
                boolean disabled = name.endsWith(DISABLED);
                String original = disabled ? name.substring(0, name.length() - DISABLED.length()) : name;
                if (!original.endsWith(type.extension) || !Files.isRegularFile(file)) {
                    continue;
                }
                Item item = document.items().stream().filter(i -> i.type() == type && i.file().equals(original))
                        .findFirst().orElse(null);
                entries.add(new Entry(type, file, item == null ? original : item.title(),
                        type == ContentType.MOD ? !disabled : active.contains(original), item));
            }
        }
        return entries;
    }

    public synchronized Optional<Item> installed(Profile profile, String project) throws IOException {
        Document document = document(profile);
        return Stream.concat(Stream.ofNullable(document.pack()), document.items().stream())
                .filter(i -> i.project().equals(project)).findFirst();
    }

    /** Modpack del que procede el perfil. */
    public synchronized Optional<Item> pack(Profile profile) throws IOException {
        return Optional.ofNullable(document(profile).pack());
    }

    // --- Instalación

    /**
     * Prepara la instalación de un proyecto y de lo que necesite. No cambia nada.
     *
     * @param exact versión concreta, o nulo para la más reciente estable
     */
    public Plan plan(Profile profile, GameVersion version, Project project, String exact) throws IOException {
        return plan(profile, version, project.title(), List.of(project), exact == null ? Map.of() : Map.of(project.id(), exact));
    }

    /** Actualiza varios a la vez, con las dependencias que hagan falta. */
    public Plan planUpdates(Profile profile, GameVersion version, List<Update> updates) throws IOException {
        List<Project> projects = new ArrayList<>();
        Map<String, String> exact = new HashMap<>();
        for (Update update : updates) {
            Item i = update.item();
            projects.add(new Project(i.project(), i.slug(), i.type(), i.title(), "", i.author(), i.icon(), 0, "",
                    i.license(), List.of(), List.of()));
            exact.put(i.project(), update.next().id());
        }
        String title = updates.size() == 1 ? updates.getFirst().item().title() : updates.size() + " actualizaciones";
        return plan(profile, version, title, projects, exact);
    }

    private Plan plan(Profile profile, GameVersion version, String title, List<Project> projects, Map<String, String> exact)
            throws IOException {
        Map<String, Project> wanted = new LinkedHashMap<>();
        projects.forEach(p -> wanted.put(p.id(), p));
        List<Item> present = items(profile);
        Set<String> already = new HashSet<>(provided.projects(profile, version));
        present.stream().map(Item::project).filter(p -> !wanted.containsKey(p)).forEach(already::add);

        List<Piece> pieces = new ArrayList<>();
        Set<String> optional = new java.util.LinkedHashSet<>();
        List<String> notes = new ArrayList<>();
        Resolver resolver = new Resolver(p -> modrinth.versions(p, ContentType.MOD, version.id()), false, already);
        for (Project project : projects) {
            if (project.type() == ContentType.MOD) {
                if (!resolver.add(project.id(), exact.get(project.id()))) {
                    throw new IOException(project.title() + " no tiene una versión estable para Minecraft " + version
                            + " con Fabric, o no es compatible con lo que ya tienes.");
                }
            } else {
                Version chosen = pick(project, version, exact.get(project.id()));
                pieces.add(piece(project, chosen, false));
            }
        }
        for (Version chosen : resolver.chosen()) {
            Project project = wanted.get(chosen.project());
            boolean automatic = project == null;
            Item before = present.stream().filter(i -> i.project().equals(chosen.project())).findFirst().orElse(null);
            pieces.add(piece(automatic ? modrinth.project(chosen.project()) : project, chosen,
                    before == null ? automatic : before.automatic()));
            for (Dependency d : chosen.dependencies()) {
                if (d.project() == null) {
                    continue;
                }
                if ("incompatible".equals(d.type())) {
                    present.stream().filter(i -> i.project().equals(d.project()))
                            .filter(i -> d.version() == null || d.version().equals(i.versionId())).findFirst()
                            .ifPresent(i -> notes.add("Su autor avisa de que no funciona junto a " + i.title() + "."));
                } else if ("optional".equals(d.type()) && !automatic && !already.contains(d.project()) && optional.size() < 5) {
                    optional.add(modrinth.project(d.project()).title());
                }
            }
        }
        List<Item> items = pieces.stream().map(Piece::item).toList();
        List<Item> replaced = present.stream()
                .filter(i -> items.stream().anyMatch(n -> n.project().equals(i.project()))).toList();
        return new Plan(profile, version, title, items, replaced, List.copyOf(optional), List.copyOf(notes),
                pieces.stream().map(Piece::url).toList());
    }

    private Version pick(Project project, GameVersion version, String exact) throws IOException {
        List<Version> all = modrinth.versions(project.id(), project.type(), version.id());
        return all.stream().filter(v -> exact == null ? v.stable() : v.id().equals(exact)).findFirst()
                .orElseThrow(() -> new IOException(project.title() + " no tiene una versión estable para Minecraft " + version + "."));
    }

    private static Piece piece(Project project, Version version, boolean automatic) throws IOException {
        requireFileName(version.file(), project.type());
        return new Piece(new Item(project.id(), project.slug(), project.type(), project.title(), project.author(),
                project.license(), project.icon(), version.id(), version.number(), version.published(), version.file(),
                version.sha512(), version.size(), automatic, version.dependencies().stream()
                .filter(d -> "required".equals(d.type()) && d.project() != null).map(Dependency::project).toList()),
                version.url());
    }

    private static void requireFileName(String name, ContentType type) throws IOException {
        if (name == null || !name.endsWith(type.extension) || name.length() > 200 || name.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*")) {
            throw new IOException("El archivo «" + name + "» no corresponde a este tipo de contenido.");
        }
    }

    /** Trabajo para {@link DownloadQueue}: descarga, comprueba y sólo entonces instala. */
    public DownloadQueue.Work install(Plan plan) {
        return (folder, job) -> {
            List<Download> downloads = new ArrayList<>();
            for (int i = 0; i < plan.items().size(); i++) {
                Item item = plan.items().get(i);
                downloads.add(Download.sha512(plan.urls().get(i), AppPaths.inside(folder, item.file()), item.sha512(), item.size()));
            }
            job.fetch(downloads);
            for (Item item : plan.items()) {
                PackInfo.require(item.type(), folder.resolve(item.file()));
            }
            checkMods(plan, folder);
            job.install();
            commit(plan, folder);
        };
    }

    /** Evita instalar algo con lo que Fabric se negaría a abrir el juego. */
    private void checkMods(Plan plan, Path folder) throws IOException {
        List<ModFile> added = new ArrayList<>();
        for (Item item : plan.items()) {
            if (item.type() == ContentType.MOD) {
                added.add(ModFile.read(folder.resolve(item.file())));
            }
        }
        if (added.isEmpty()) {
            return;
        }
        Set<String> replaced = new HashSet<>();
        plan.replaced().forEach(i -> replaced.add(i.file()));
        List<ModFile> all = new ArrayList<>(added);
        Map<String, String> loaded = new HashMap<>();
        for (Entry entry : entries(plan.profile(), plan.version(), ContentType.MOD)) {
            if (entry.enabled() && !replaced.contains(entry.file().getFileName().toString())) {
                ModFile mod = ModFile.read(entry.file());
                for (ModFile other : added) {
                    if (other.id().equals(mod.id())) {
                        throw new IOException("Ya tienes " + mod.name() + " en la carpeta mods (" + entry.file().getFileName()
                                + "). Elimínalo antes para no duplicarlo.");
                    }
                }
                all.add(mod);
            }
        }
        List<ModFile> performance = provided.mods(plan.profile(), plan.version());
        performance.stream().filter(p -> added.stream().noneMatch(a -> a.id().equals(p.id()))).forEach(all::add);
        all.forEach(m -> m.collect(loaded));
        provided.base(plan.version()).forEach(loaded::putIfAbsent);
        for (ModFile mod : all) {
            String problem = mod.problem(loaded);
            // Uno que ya fallaba antes no es motivo para rechazar lo nuevo.
            if (problem != null && (added.contains(mod) || added.stream().anyMatch(a -> problem.contains(a.id())))) {
                throw new IOException(problem + ". No se ha instalado nada." + (performance.contains(mod)
                        ? " Si lo prefieres, quita antes " + mod.name() + " en la pestaña Rendimiento." : ""));
            }
        }
    }

    private synchronized void commit(Plan plan, Path folder) throws IOException {
        Profile profile = plan.profile();
        requireClosed();
        Document before = document(profile);
        List<Path> old = new ArrayList<>();
        Set<String> disabled = new HashSet<>();
        for (Item item : plan.replaced()) {
            Path file = file(profile, item);
            if (Files.exists(file.resolveSibling(file.getFileName() + DISABLED))) {
                disabled.add(item.project());
                file = file.resolveSibling(file.getFileName() + DISABLED);
            }
            old.add(file);
        }
        for (Item item : plan.items()) {
            old.add(file(profile, item)); // uno con el mismo nombre añadido a mano
        }
        List<String> packs = activePacks(profile);
        String shader = activeShader(profile).orElse(null);
        setAside(profile, before, old, (plan.replaced().isEmpty() ? "Antes de instalar " : "Antes de actualizar ") + plan.title());

        List<Item> items = new ArrayList<>(before.items());
        items.removeAll(plan.replaced());
        for (Item item : plan.items()) {
            Path target = file(profile, item);
            Files.createDirectories(target.getParent());
            if (disabled.contains(item.project())) {
                target = target.resolveSibling(target.getFileName() + DISABLED);
            }
            Files.move(folder.resolve(item.file()), target, StandardCopyOption.REPLACE_EXISTING);
            items.add(item);
        }
        write(profile, new Document(1, items, before.pack(), before.packFiles()));

        // Lo que sustituye a algo activo queda activo. Lo nuevo también, salvo los shaders, que bajan los FPS.
        for (Item item : plan.items()) {
            Item previous = plan.replaced().stream().filter(i -> i.project().equals(item.project())).findFirst().orElse(null);
            if (item.type() == ContentType.RESOURCE_PACK) {
                List<String> next = new ArrayList<>(activePacks(profile));
                if (previous == null) {
                    next.remove(item.file());
                    next.add(item.file());
                } else if (packs.contains(previous.file())) {
                    next = new ArrayList<>(packs);
                    next.replaceAll(f -> f.equals(previous.file()) ? item.file() : f);
                }
                setActivePacks(profile, plan.version(), next);
            } else if (item.type() == ContentType.SHADER && previous != null && previous.file().equals(shader)) {
                setActiveShader(profile, item.file());
            }
        }
    }

    /** Copia al perfil un archivo elegido por el jugador. Sólo si es del tipo correcto. */
    public synchronized void importFile(Profile profile, GameVersion version, ContentType type, Path source) throws IOException {
        requireClosed();
        String name = source.getFileName().toString();
        requireFileName(name, type);
        PackInfo.require(type, source);
        Path target = AppPaths.inside(folder(profile, type), name);
        if (Files.exists(target) || Files.exists(target.resolveSibling(name + DISABLED))) {
            throw new IOException("Ya hay un archivo llamado " + name + " en este perfil.");
        }
        if (type == ContentType.MOD) {
            String id = ModFile.read(source).id();
            for (Entry entry : entries(profile, version, type)) {
                if (ModFile.read(entry.file()).id().equals(id)) {
                    throw new IOException("Ya tienes ese mod en " + entry.file().getFileName() + ".");
                }
            }
        }
        Files.createDirectories(target.getParent());
        Files.copy(source, target);
    }

    // --- Cambios en lo instalado

    public synchronized void setEnabled(Profile profile, GameVersion version, Entry entry, boolean enabled) throws IOException {
        requireClosed();
        if (entry.enabled() == enabled) {
            return;
        }
        String name = entry.file().getFileName().toString();
        switch (entry.type()) {
            case MOD -> Files.move(entry.file(), entry.file().resolveSibling(
                    enabled ? name.substring(0, name.length() - DISABLED.length()) : name + DISABLED));
            case RESOURCE_PACK -> {
                List<String> packs = new ArrayList<>(activePacks(profile));
                packs.remove(name);
                if (enabled) {
                    packs.add(name);
                }
                setActivePacks(profile, version, packs);
            }
            case SHADER -> setActiveShader(profile, enabled ? name : null);
            case MODPACK -> throw new IllegalArgumentException("Un modpack es un perfil");
        }
    }

    /** @return dependencias que ya no usa ningún otro mod, por si el jugador también quiere quitarlas */
    public synchronized List<Entry> remove(Profile profile, GameVersion version, Entry entry) throws IOException {
        requireClosed();
        Document before = document(profile);
        Item item = entry.item();
        if (item != null) {
            List<String> users = before.items().stream().filter(i -> i.requires().contains(item.project())).map(Item::title).toList();
            if (!users.isEmpty()) {
                throw new IOException("Lo necesita " + String.join(", ", users) + ". Elimina eso primero.");
            }
        }
        if (entry.type() != ContentType.MOD && entry.enabled()) {
            setEnabled(profile, version, entry, false);
        }
        setAside(profile, before, List.of(entry.file()), "Antes de eliminar " + entry.name());
        if (item == null) {
            return List.of();
        }
        List<Item> left = new ArrayList<>(before.items());
        left.remove(item);
        write(profile, new Document(1, left, before.pack(), before.packFiles()));
        Set<String> needed = new HashSet<>();
        left.forEach(i -> needed.addAll(i.requires()));
        return entries(profile, version, ContentType.MOD).stream().filter(e -> e.item() != null && e.item().automatic()
                && item.requires().contains(e.item().project()) && !needed.contains(e.item().project())).toList();
    }

    /** Borra los ajustes que el jugador haya cambiado en un shader, que Iris guarda junto a él. */
    public synchronized void resetShader(Entry shader) throws IOException {
        requireClosed();
        Files.deleteIfExists(shader.file().resolveSibling(shader.file().getFileName() + ".txt"));
    }

    // --- Paquetes de recursos: el último de la lista tapa a los anteriores

    /** Archivos activos, del menos al más prioritario. */
    public synchronized List<String> activePacks(Profile profile) throws IOException {
        return new GameOptions(paths.profile(profile.id())).list("resourcePacks").stream().filter(ContentLibrary::isFile)
                .map(p -> p.replaceFirst("^file/", "")).toList();
    }

    public synchronized void setActivePacks(Profile profile, GameVersion version, List<String> files) throws IOException {
        requireClosed();
        GameOptions options = new GameOptions(paths.profile(profile.id()));
        String prefix = version.released().compareTo("2018-07-18") < 0 ? "" : "file/"; // cambió en la 1.13
        List<String> names = files.stream().map(f -> prefix + f).toList();
        List<String> all = new ArrayList<>(options.list("resourcePacks").stream().filter(p -> !isFile(p)).toList());
        all.addAll(names);
        options.setList("resourcePacks", all);
        // Sin esto Minecraft quita al abrirse los que declaran otra versión, aunque el jugador los haya elegido.
        options.setList("incompatibleResourcePacks", names);
        options.save();
    }

    private static boolean isFile(String pack) {
        return pack.startsWith("file/") || pack.endsWith(".zip");
    }

    // --- Shaders, con el archivo de configuración de Iris

    public synchronized Optional<String> activeShader(Profile profile) throws IOException {
        Properties iris = iris(profile);
        String pack = iris.getProperty("shaderPack", "");
        return Boolean.parseBoolean(iris.getProperty("enableShaders", "true")) && !pack.isBlank() ? Optional.of(pack) : Optional.empty();
    }

    private void setActiveShader(Profile profile, String file) throws IOException {
        Properties iris = iris(profile);
        iris.setProperty("enableShaders", String.valueOf(file != null));
        if (file != null) {
            iris.setProperty("shaderPack", file);
        }
        Path target = irisFile(profile);
        Files.createDirectories(target.getParent());
        try (OutputStream out = Files.newOutputStream(target)) {
            iris.store(out, null);
        }
    }

    private Properties iris(Profile profile) throws IOException {
        Properties properties = new Properties();
        if (Files.exists(irisFile(profile))) {
            try (InputStream in = Files.newInputStream(irisFile(profile))) {
                properties.load(in);
            } catch (IllegalArgumentException e) {
                return new Properties(); // dañado: Iris también lo ignoraría
            }
        }
        return properties;
    }

    private Path irisFile(Profile profile) {
        return paths.profile(profile.id()).resolve("config").resolve("iris.properties");
    }

    // --- Actualizaciones

    /** Consulta cada proyecto instalado. Sólo propone versiones estables publicadas después de la actual. */
    public List<Update> updates(Profile profile, GameVersion version) throws IOException {
        List<Update> updates = new ArrayList<>();
        for (Item item : items(profile)) {
            modrinth.versions(item.project(), item.type(), version.id()).stream().filter(Version::stable).findFirst()
                    .filter(v -> !v.id().equals(item.versionId()) && v.published().compareTo(item.published()) > 0)
                    .ifPresent(v -> updates.add(new Update(item, v)));
        }
        return updates;
    }

    // --- Modpacks

    /** Descarga un modpack y crea un perfil nuevo con él. */
    public DownloadQueue.Work installPack(Project project, GameVersion version, java.util.function.Function<String, Optional<GameVersion>> catalog,
                                          java.util.function.Consumer<Profile> created) throws IOException {
        Version chosen = pick(project, version, null);
        Piece piece = piece(project, chosen, false);
        return (folder, job) -> {
            Modpack pack = download(piece, folder, job);
            GameVersion minecraft = catalog.apply(pack.minecraft()).orElseThrow(
                    () -> new IOException("El modpack usa Minecraft " + pack.minecraft() + ", que no está disponible."));
            job.fetch(pack.downloads(folder.resolve("files")));
            job.install();
            String name = project.title().length() > 40 ? project.title().substring(0, 40).strip() : project.title();
            Profile profile = profiles.create(name, minecraft);
            try {
                copyPack(profile, pack, folder, piece.item(), Document.EMPTY);
            } catch (IOException | RuntimeException e) {
                profiles.delete(profile.id());
                throw e;
            }
            created.accept(profile);
        };
    }

    /** Cambia los archivos del modpack y conserva los mundos, los ajustes y lo que haya añadido el jugador. */
    public DownloadQueue.Work updatePack(Profile profile, GameVersion version, Update update) throws IOException {
        Item old = update.item();
        Piece piece = piece(new Project(old.project(), old.slug(), old.type(), old.title(), "", old.author(), old.icon(), 0,
                "", old.license(), List.of(), List.of()), update.next(), false);
        return (folder, job) -> {
            Modpack pack = download(piece, folder, job);
            if (!pack.minecraft().equals(version.id())) {
                throw new IOException("La versión nueva usa Minecraft " + pack.minecraft() + ". Instálala como un perfil nuevo.");
            }
            job.fetch(pack.downloads(folder.resolve("files")));
            job.install();
            synchronized (this) {
                requireClosed();
                Document before = document(profile);
                List<Path> files = new ArrayList<>();
                for (String file : before.packFiles()) {
                    files.add(AppPaths.inside(paths.profile(profile.id()), file));
                }
                setAside(profile, before, files, "Antes de actualizar " + old.title());
                copyPack(profile, pack, folder, piece.item(), before);
            }
        };
    }

    public Optional<Update> packUpdate(Profile profile, GameVersion version) throws IOException {
        Item pack = pack(profile).orElse(null);
        return pack == null ? Optional.empty() : modrinth.versions(pack.project(), ContentType.MODPACK, version.id()).stream()
                .filter(Version::stable).findFirst()
                .filter(v -> !v.id().equals(pack.versionId()) && v.published().compareTo(pack.published()) > 0)
                .map(v -> new Update(pack, v));
    }

    private static Modpack download(Piece piece, Path folder, DownloadQueue.Job job) throws IOException {
        Path file = AppPaths.inside(folder, piece.item().file());
        job.fetch(List.of(Download.sha512(piece.url(), file, piece.item().sha512(), piece.item().size())));
        return Modpack.read(file);
    }

    private synchronized void copyPack(Profile profile, Modpack pack, Path folder, Item item, Document before) throws IOException {
        Path root = paths.profile(profile.id());
        for (Modpack.PackFile file : pack.files()) {
            Path target = AppPaths.inside(root, file.path());
            Files.createDirectories(target.getParent());
            Files.move(AppPaths.inside(folder.resolve("files"), file.path()), target, StandardCopyOption.REPLACE_EXISTING);
        }
        pack.extractOverrides(root);
        write(profile, new Document(1, before.items(), item, pack.files().stream().map(Modpack.PackFile::path).toList()));
    }

    // --- Puntos de restauración

    public synchronized List<RestorePoint> restorePoints(Profile profile) throws IOException {
        List<RestorePoint> points = new ArrayList<>();
        if (Files.isDirectory(restoreFolder(profile))) {
            try (Stream<Path> folders = Files.list(restoreFolder(profile))) {
                for (Path folder : folders.sorted(Comparator.reverseOrder()).toList()) {
                    JsonFiles.read(folder.resolve("point.json"), Saved.class).ifPresent(
                            s -> points.add(new RestorePoint(folder.getFileName().toString(), s.date(), s.label())));
                }
            }
        }
        return points;
    }

    /** Aparta los archivos que se van a cambiar y guarda la lista actual. */
    private void setAside(Profile profile, Document before, List<Path> files, String label) throws IOException {
        Path root = paths.profile(profile.id());
        Path point = restoreFolder(profile).resolve(String.valueOf(System.currentTimeMillis()));
        List<String> moved = new ArrayList<>();
        List<String> packs = activePacks(profile);
        for (Path file : files) {
            if (Files.isRegularFile(file)) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                Path target = AppPaths.inside(point.resolve("files"), relative);
                Files.createDirectories(target.getParent());
                Files.move(file, target);
                moved.add(relative);
            }
        }
        JsonFiles.write(point.resolve("point.json"), new Saved(Instant.now().toString(), label, before, moved, packs));
        List<RestorePoint> points = restorePoints(profile);
        for (RestorePoint old : points.subList(Math.min(points.size(), MAX_RESTORE_POINTS), points.size())) {
            DataCleaner.deleteInside(paths, restoreFolder(profile).resolve(old.id()));
        }
    }

    /** Deja mods, paquetes y shaders como estaban en ese momento. Los puntos posteriores dejan de tener sentido. */
    public synchronized void restore(Profile profile, GameVersion version, RestorePoint chosen) throws IOException {
        requireClosed();
        // De uno en uno, del más reciente al elegido: cada punto sólo guarda lo que cambió en su momento.
        for (RestorePoint point : restorePoints(profile)) {
            undo(profile, version, point);
            if (point.id().equals(chosen.id())) {
                return;
            }
        }
    }

    private void undo(Profile profile, GameVersion version, RestorePoint point) throws IOException {
        Path root = paths.profile(profile.id());
        Path folder = AppPaths.inside(restoreFolder(profile), point.id());
        Saved saved = JsonFiles.read(folder.resolve("point.json"), Saved.class)
                .orElseThrow(() -> new IOException("El punto de restauración está dañado."));
        Document now = document(profile);
        for (Item item : now.items()) {
            if (!saved.library().items().contains(item)) {
                Path file = file(profile, item);
                Files.deleteIfExists(file);
                Files.deleteIfExists(file.resolveSibling(file.getFileName() + DISABLED));
            }
        }
        for (String file : now.packFiles()) {
            if (!saved.library().packFiles().contains(file)) {
                Files.deleteIfExists(AppPaths.inside(root, file));
            }
        }
        for (String file : saved.files()) {
            Path target = AppPaths.inside(root, file);
            Files.createDirectories(target.getParent());
            Files.move(AppPaths.inside(folder.resolve("files"), file), target, StandardCopyOption.REPLACE_EXISTING);
        }
        write(profile, saved.library());
        setActivePacks(profile, version, saved.resourcePacks());
        DataCleaner.deleteInside(paths, folder);
    }

    // --- Archivos

    private synchronized List<Item> items(Profile profile) throws IOException {
        return document(profile).items();
    }

    private Document document(Profile profile) throws IOException {
        return JsonFiles.read(documentFile(profile), Document.class).orElse(Document.EMPTY);
    }

    private void write(Profile profile, Document document) throws IOException {
        JsonFiles.write(documentFile(profile), document);
    }

    private Path documentFile(Profile profile) {
        return paths.profile(profile.id()).resolve("kaldrun").resolve("content.json");
    }

    private Path restoreFolder(Profile profile) {
        return paths.profile(profile.id()).resolve("kaldrun").resolve("restore");
    }

    private Path folder(Profile profile, ContentType type) {
        return paths.profile(profile.id()).resolve(type.folder);
    }

    private Path file(Profile profile, Item item) {
        return AppPaths.inside(folder(profile, item.type()), item.file());
    }

    private void requireClosed() throws IOException {
        if (gameRunning.getAsBoolean()) {
            throw new IOException("Cierra Minecraft antes de cambiar el contenido del perfil.");
        }
    }
}
