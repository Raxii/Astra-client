package kaldrun.launcher.content;

import kaldrun.launcher.BuildInfo;
import kaldrun.launcher.Services;
import kaldrun.launcher.content.ContentLibrary.Entry;
import kaldrun.launcher.content.ContentLibrary.Plan;
import kaldrun.launcher.content.ContentLibrary.Update;
import kaldrun.launcher.content.DownloadQueue.Job;
import kaldrun.launcher.content.DownloadQueue.State;
import kaldrun.launcher.content.Modrinth.Project;
import kaldrun.launcher.content.Modrinth.Results;
import kaldrun.launcher.content.Modrinth.Sort;
import kaldrun.launcher.content.Modrinth.Version;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.net.LocalDownloader;
import kaldrun.launcher.performance.PerformanceEngine;
import kaldrun.launcher.performance.PerformanceMod;
import kaldrun.launcher.profile.Profile;

import java.io.IOException;
import java.nio.file.Files;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Herramienta de desarrollo: ver la tarea Gradle {@code hubCheck}. */
final class HubCheck {

    private interface Check {
        /** @return detalle que se muestra si va bien */
        String run() throws Exception;
    }

    private static int failed;
    private static Services s;
    private static GameVersion version;

    private HubCheck() {
    }

    public static void main(String[] args) throws Exception {
        AppPaths paths = AppPaths.forCurrentUser("AZKERON");
        paths.createRoot();
        s = new Services(BuildInfo.load(), paths);
        s.catalog.refresh();
        version = s.catalog.find("1.21.1").orElseThrow();
        ContentLibrary library = s.content;

        // Las búsquedas de la interfaz, con sus categorías.
        check("1 buscar mods", () -> search("zoom", ContentType.MOD, List.of()));
        check("2 buscar texturas", () -> search("", ContentType.RESOURCE_PACK, List.of("combat", "16x")));
        check("3 buscar shaders", () -> search("", ContentType.SHADER, List.of("potato")));

        Profile performance = s.profiles.create("Rendimiento", version);
        check("4 Sodium y el conjunto de rendimiento", () -> {
            var loadout = s.performance.prepare(performance, version, false, (stage, done, total) -> { });
            require(loadout.notes().isEmpty(), loadout.notes().toString());
            require(s.performance.state(performance).current().find(PerformanceMod.SODIUM).isPresent(), "sin Sodium");
            return s.performance.state(performance).current().entries().stream().map(e -> e.name() + " " + e.version())
                    .collect(Collectors.joining(", "));
        });

        Profile manual = s.profiles.create("Manual", version);
        s.performance.setEnabled(manual, false);
        check("5 y 8 Iris trae el Sodium que necesita", () -> {
            Plan plan = library.plan(manual, version, s.modrinth.project(PerformanceMod.IRIS), null);
            require(plan.items().stream().filter(ContentLibrary.Item::automatic).anyMatch(i -> i.project().equals(PerformanceMod.SODIUM)), plan.toString());
            await(s.downloads.add(plan.title(), library.install(plan)), State.DONE);
            Map<String, String> loaded = new java.util.HashMap<>(s.performance.base(version));
            for (Entry e : library.entries(manual, version, ContentType.MOD)) {
                ModFile.read(e.file()).collect(loaded);
            }
            for (Entry e : library.entries(manual, version, ContentType.MOD)) {
                String problem = ModFile.read(e.file()).problem(loaded);
                require(problem == null, problem);
            }
            return names(manual, ContentType.MOD);
        });
        check("  no deja quitar lo que otro necesita", () -> {
            Entry sodium = library.entries(manual, version, ContentType.MOD).stream()
                    .filter(e -> e.item().project().equals(PerformanceMod.SODIUM)).findFirst().orElseThrow();
            return rejected(() -> String.valueOf(library.remove(manual, version, sodium)));
        });
        check("6 paquete de recursos", () -> {
            Project pack = s.modrinth.search("low fire", ContentType.RESOURCE_PACK, List.of(), version.id(), Sort.DOWNLOADS, 0).projects().getFirst();
            install(manual, pack, null);
            require(library.activePacks(manual).size() == 1, "no quedó activo");
            Entry entry = library.entries(manual, version, ContentType.RESOURCE_PACK).getFirst();
            PackInfo info = PackInfo.read(entry.file());
            library.setEnabled(manual, version, entry, false);
            require(library.activePacks(manual).isEmpty(), "no se desactivó");
            return entry.name() + ", formato " + info.format();
        });
        check("7 shader", () -> {
            Project shader = s.modrinth.search("", ContentType.SHADER, List.of("potato"), version.id(), Sort.DOWNLOADS, 0).projects().getFirst();
            install(manual, shader, null);
            require(library.activeShader(manual).isEmpty(), "se activó solo");
            Entry entry = library.entries(manual, version, ContentType.SHADER).getFirst();
            library.setEnabled(manual, version, entry, true);
            require(library.activeShader(manual).isPresent(), "no se activó");
            return entry.name();
        });
        check("9 rechaza un mod incompatible", () -> {
            Project vulkan = s.modrinth.search("vulkanmod", ContentType.MOD, List.of(), version.id(), Sort.RELEVANCE, 0).projects().getFirst();
            int before = library.entries(performance, version, ContentType.MOD).size();
            String reason;
            try {
                Plan plan = library.plan(performance, version, vulkan, null);
                Job job = s.downloads.add(plan.title(), library.install(plan));
                await(job, State.FAILED);
                reason = job.error();
            } catch (IOException e) {
                reason = e.getMessage();
            }
            require(library.entries(performance, version, ContentType.MOD).size() == before, "quedó instalado");
            return vulkan.title() + ": " + reason;
        });
        check("10 cancelar una descarga", () -> {
            Project big = s.modrinth.search("faithful 64x", ContentType.RESOURCE_PACK, List.of(), version.id(), Sort.RELEVANCE, 0).projects().getFirst();
            Plan plan = library.plan(performance, version, big, null);
            Job job = s.downloads.add(plan.title(), library.install(plan));
            while (job.done() == 0 && job.state() != State.FAILED) {
                Thread.sleep(2);
            }
            long at = job.done();
            s.downloads.cancel(job);
            await(job, State.CANCELLED);
            require(library.entries(performance, version, ContentType.RESOURCE_PACK).isEmpty(), "quedó instalado");
            return big.title() + ", cancelada con " + at / 1024 + " de " + plan.size() / 1024 + " KB";
        });
        check("11 y 12 actualizar y volver atrás", () -> {
            Project mod = s.modrinth.project("mOgUt4GM"); // Mod Menu
            List<Version> all = s.modrinth.versions(mod.id(), ContentType.MOD, version.id()).stream().filter(Version::stable).toList();
            Profile old = s.profiles.create("Actualizar", version);
            s.performance.setEnabled(old, false);
            install(old, mod, all.getLast().id());
            List<Update> updates = library.updates(old, version);
            require(updates.stream().anyMatch(u -> u.next().id().equals(all.getFirst().id())), "no propone la nueva: " + updates);
            require(!s.modrinth.changelog(all.getFirst().id()).isBlank(), "sin lista de cambios");
            Plan plan = library.planUpdates(old, version, updates);
            await(s.downloads.add(plan.title(), library.install(plan)), State.DONE);
            require(names(old, ContentType.MOD).contains(all.getFirst().number()), names(old, ContentType.MOD));
            library.restore(old, version, library.restorePoints(old).getFirst());
            require(names(old, ContentType.MOD).contains(all.getLast().number()), names(old, ContentType.MOD));
            require(library.entries(old, version, ContentType.MOD).stream().allMatch(e -> e.item() != null), "archivos sueltos");
            return all.getLast().number() + " → " + all.getFirst().number() + " → " + all.getLast().number();
        });
        check("13 sin conexión", () -> {
            var offline = LocalDownloader.offline();
            var engine = new PerformanceEngine(paths, offline, new Modrinth(offline), s.info.fabricLoader(), s.installer::ownMods, () -> false);
            int jars = engine.prepare(performance, version, false, (stage, done, total) -> { }).jars().size();
            require(jars >= 10, "sólo " + jars);
            var content = new ContentLibrary(paths, new Modrinth(offline), s.profiles, engine, () -> false);
            require(content.entries(manual, version, ContentType.MOD).size() >= 2, "la biblioteca está vacía");
            var fresh = engine.prepare(s.profiles.create("Nuevo", version), version, false, (stage, done, total) -> { });
            require(fresh.jars().isEmpty() && !fresh.notes().isEmpty(), "un perfil nuevo debería avisar y abrir sin mods");
            return jars + " mods listos";
        });
        check("14 perfiles separados", () -> {
            require(Files.notExists(paths.profile(performance.id()).resolve("mods")) && Files.notExists(paths.profile(performance.id())
                    .resolve("shaderpacks")), "el otro perfil ha cambiado");
            return "correcto";
        });
        check("  modpack en su propio perfil", () -> {
            Project pack = s.modrinth.search("simply optimized", ContentType.MODPACK, List.of(), version.id(), Sort.RELEVANCE, 0).projects().getFirst();
            int before = s.profiles.all().size();
            Profile[] created = new Profile[1];
            await(s.downloads.add(pack.title(), library.installPack(pack, version, s.catalog::find, p -> created[0] = p)), State.DONE);
            require(s.profiles.all().size() == before + 1 && library.pack(created[0]).isPresent(), "sin perfil");
            return pack.title() + ", " + library.entries(created[0], version, ContentType.MOD).size() + " mods";
        });
        s.downloads.close();
        check("  sin restos temporales", () -> {
            require(Files.notExists(paths.temp().resolve("hub")), "quedan archivos");
            return "correcto";
        });
        System.out.println(failed == 0 ? "HUB correcto" : "HUB con " + failed + " fallos");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void check(String name, Check check) {
        try {
            System.out.println("BIEN  " + name + ": " + check.run());
        } catch (Exception e) {
            failed++;
            System.out.println("FALLO " + name + ": " + e);
        }
    }

    private static String search(String text, ContentType type, List<String> categories) throws IOException {
        Results results = s.modrinth.search(text, type, categories, version.id(), Sort.DOWNLOADS, 0);
        require(!results.projects().isEmpty() && results.projects().stream().allMatch(p -> p.type() == type), "sin resultados");
        return results.total() + " resultados, primero " + results.projects().getFirst().title();
    }

    private static void install(Profile profile, Project project, String exact) throws Exception {
        Plan plan = s.content.plan(profile, version, project, exact);
        await(s.downloads.add(plan.title(), s.content.install(plan)), State.DONE);
    }

    private static void await(Job job, State wanted) throws Exception {
        long end = System.nanoTime() + 180_000_000_000L;
        while (List.of(State.WAITING, State.RUNNING).contains(job.state()) && System.nanoTime() < end) {
            Thread.sleep(20);
        }
        require(job.state() == wanted, job.title + ": " + job.state() + " " + job.error());
    }

    private static String rejected(Check action) throws Exception {
        try {
            action.run();
        } catch (IOException e) {
            return e.getMessage();
        }
        throw new IllegalStateException("se aceptó");
    }

    private static String names(Profile profile, ContentType type) throws IOException {
        return s.content.entries(profile, version, type).stream()
                .map(e -> e.name() + " " + (e.item() == null ? "" : e.item().version())).collect(Collectors.joining(", "));
    }

    private static void require(boolean condition, String problem) {
        if (!condition) {
            throw new IllegalStateException(problem);
        }
    }
}
