package kaldrun.launcher.ui;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import kaldrun.launcher.content.ContentLibrary;
import kaldrun.launcher.content.ContentLibrary.Plan;
import kaldrun.launcher.content.ContentType;
import kaldrun.launcher.content.Modrinth.Project;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.performance.PerformanceMod;
import kaldrun.launcher.performance.PerformanceState;
import kaldrun.launcher.profile.Profile;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/** Centro de contenido: buscar, instalar y administrar lo que usa el perfil activo. */
final class HubPage {

    enum Tab {
        DISCOVER("Descubrir"), PERFORMANCE("Rendimiento"), MODS("Mods"), PACKS("Texturas"), SHADERS("Shaders"),
        MODPACKS("Modpacks"), LIBRARY("Biblioteca"), DOWNLOADS("Descargas");

        final String title;

        Tab(String title) {
            this.title = title;
        }

        static Tab of(ContentType type) {
            return switch (type) {
                case MOD -> MODS;
                case RESOURCE_PACK -> PACKS;
                case SHADER -> SHADERS;
                case MODPACK -> MODPACKS;
            };
        }
    }

    final MainWindow window;
    final Profile profile;
    /** Nulo si la lista de versiones no la conoce. */
    final GameVersion version;

    HubPage(MainWindow window) {
        this.window = window;
        this.profile = window.services.profiles.selected();
        this.version = window.services.catalog.find(profile.minecraftVersion()).orElse(null);
    }

    Region view() {
        Tab tab = window.hubTab;
        Node content = switch (tab) {
            case DISCOVER -> new HubCatalog(this).discover();
            case PERFORMANCE -> new PerformanceMods(window, profile, version).view();
            case MODS -> new HubCatalog(this).search(ContentType.MOD);
            case PACKS -> new HubCatalog(this).search(ContentType.RESOURCE_PACK);
            case SHADERS -> new HubCatalog(this).search(ContentType.SHADER);
            case MODPACKS -> new HubCatalog(this).search(ContentType.MODPACK);
            case LIBRARY -> new HubLibrary(this).view();
            case DOWNLOADS -> new HubDownloads(window).view();
        };
        VBox.setVgrow(content, Priority.ALWAYS);
        Node tabs = Ui.segmented(Tab.values(), tab, t -> t.title, null, this::open);
        tabs.getStyleClass().add("dense");
        return Ui.page("Hub", "Para el perfil «" + profile.name() + "», con Minecraft " + profile.minecraftVersion()
                + ". Los demás perfiles no cambian.",
                tabs, content);
    }

    void open(Tab tab) {
        window.hubTab = tab;
        window.hubProject = null;
        window.show(MainWindow.Page.HUB);
    }

    /** Motivo por el que ese tipo no se puede usar en el perfil, o nulo. */
    String unavailable(ContentType type) {
        if (version == null) {
            return "No se encuentra Minecraft " + profile.minecraftVersion() + " en la lista de versiones.";
        }
        boolean needsFabric = type == ContentType.MOD || type == ContentType.SHADER;
        return needsFabric && !version.fabric()
                ? "Minecraft " + version + " no tiene Fabric, así que no admite mods ni shaders. Las texturas sí funcionan." : null;
    }

    static PerformanceMod managed(Project project) {
        return PerformanceMod.ALL.stream().filter(m -> m.project().equals(project.id())).findFirst().orElse(null);
    }

    boolean isInstalled(Project project) throws IOException {
        if (version != null && version.kaldrun() && project.id().equals(PerformanceMod.FABRIC_API)) {
            return true; // la carga siempre el cliente
        }
        PerformanceMod managed = managed(project);
        if (managed != null) {
            PerformanceState state = window.services.performance.state(profile);
            if (state.enabled() && state.uses(managed)) {
                return true;
            }
        }
        return window.services.content.installed(profile, project.id()).isPresent();
    }

    /** Muestra qué se va a instalar y, si el jugador acepta, lo pone en la cola. */
    void install(Project project, String exactVersion) {
        PerformanceMod managed = managed(project);
        if (managed != null && exactVersion == null) {
            installManaged(managed);
        } else if (project.type() == ContentType.MODPACK) {
            installPack(project);
        } else {
            window.run(() -> window.services.content.plan(profile, version, project, exactVersion), plan -> confirm(plan, project.type()),
                    e -> window.error("No se puede instalar " + project.title(), e));
        }
    }

    /** Sodium, Iris y los demás de la lista los lleva el motor de rendimiento: así nunca hay dos copias. */
    private void installManaged(PerformanceMod mod) {
        window.run(() -> {
            window.services.performance.setEnabled(profile, true);
            window.services.performance.use(profile, mod, true);
            var update = window.services.performance.check(profile, version);
            if (update.next().find(mod.project()).isEmpty()) {
                window.services.performance.use(profile, mod, false);
                throw new IOException("No hay una versión para Minecraft " + version + " que funcione con el resto de optimizaciones.");
            }
            return update;
        }, update -> window.services.downloads.add(mod.name(), (folder, job) -> {
            job.fetch(window.services.performance.downloads(update));
            job.install();
            window.services.performance.apply(profile, update, (stage, done, total) -> { });
        }), e -> window.error("No se puede instalar " + mod.name(), e));
    }

    void confirm(Plan plan, ContentType type) {
        boolean needsIris = type == ContentType.SHADER && !irisReady();
        StringBuilder text = new StringBuilder();
        plan.items().forEach(i -> text.append("•  ").append(i.title()).append(" ").append(i.version())
                .append(i.automatic() ? ", necesario" : "").append("  (").append(Ui.size(i.size())).append(", licencia ")
                .append(i.license()).append(")\n"));
        if (needsIris) {
            text.append("•  Iris, necesario para usar shaders\n");
        }
        if (!plan.replaced().isEmpty()) {
            text.append("\nSustituye a: ").append(plan.replaced().stream().map(i -> i.title() + " " + i.version())
                    .collect(Collectors.joining(", "))).append(". Podrás volver atrás desde Biblioteca.\n");
        }
        if (!plan.optional().isEmpty()) {
            text.append("\nEl autor también recomienda: ").append(String.join(", ", plan.optional())).append(".\n");
        }
        if (type == ContentType.SHADER) {
            text.append("\nLos shaders reducen los FPS, a veces mucho. Este queda apagado hasta que lo actives.\n");
        }
        plan.notes().forEach(n -> text.append("\nAviso: ").append(n).append('\n'));
        if (!window.confirm("¿Instalar en «" + profile.name() + "»?", text.toString().strip(), "Instalar")) {
            return;
        }
        if (needsIris) {
            installManaged(PerformanceMod.ALL.stream().filter(m -> m.project().equals(PerformanceMod.IRIS)).findFirst().orElseThrow());
        }
        window.services.downloads.add(plan.title(), window.services.content.install(plan));
        window.hubNotice("Descargando " + plan.title());
    }

    private boolean irisReady() {
        try {
            PerformanceState state = window.services.performance.state(profile);
            return window.services.content.installed(profile, PerformanceMod.IRIS).isPresent() || state.enabled()
                    && state.current() != null && state.current().find(PerformanceMod.IRIS).isPresent()
                    && PerformanceMod.ALL.stream().filter(m -> m.project().equals(PerformanceMod.IRIS)).allMatch(state::uses);
        } catch (IOException e) {
            return false;
        }
    }

    private void installPack(Project project) {
        if (!window.confirm("¿Instalar " + project.title() + "?", "Se creará un perfil nuevo con su nombre. Tus otros perfiles "
                + "no cambian.\n\nLicencia: " + project.license(), "Instalar")) {
            return;
        }
        window.run(() -> window.services.content.installPack(project, version, window.services.catalog::find,
                // El modpack ya trae sus propias optimizaciones.
                created -> window.attemptQuietly(() -> {
                    window.services.performance.setEnabled(created, false);
                    return null;
                })), work -> {
            window.services.downloads.add(project.title(), work);
            window.hubNotice("Descargando " + project.title());
        }, e -> window.error("No se puede instalar " + project.title(), e));
    }

    /** Ofrece quitar lo que sólo hacía falta para el mod eliminado. */
    void offerOrphans(List<ContentLibrary.Entry> orphans) {
        if (orphans.isEmpty()) {
            return;
        }
        String names = orphans.stream().map(ContentLibrary.Entry::name).collect(Collectors.joining(", "));
        if (window.confirm("¿Quitar también lo que ya no se usa?", names + " sólo estaba porque lo necesitaba el mod que has eliminado.",
                "Quitar")) {
            for (ContentLibrary.Entry orphan : orphans) {
                window.attempt("No se pudo eliminar " + orphan.name(), () -> window.services.content.remove(profile, version, orphan));
            }
        }
    }

    void message(String title, String text) {
        window.message(Alert.AlertType.INFORMATION, title, text);
    }
}
