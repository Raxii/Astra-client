package kaldrun.launcher.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import kaldrun.launcher.content.ContentType;
import kaldrun.launcher.content.Modrinth;
import kaldrun.launcher.content.Modrinth.Details;
import kaldrun.launcher.content.Modrinth.Project;
import kaldrun.launcher.content.Modrinth.Results;
import kaldrun.launcher.content.Modrinth.Sort;
import kaldrun.launcher.content.Modrinth.Version;

import java.util.List;
import java.util.Map;

/** Búsqueda en Modrinth y ficha de cada proyecto. */
final class HubCatalog {

    private static final double ICON = 48;
    private static final int SHOWN_VERSIONS = 8;
    private static final int MAX_DESCRIPTION = 4000;

    /** Filtro con nombre propio. @param query palabras que se añaden cuando Modrinth no tiene esa categoría */
    private record Category(String title, List<String> tags, String query) {
        @Override
        public String toString() {
            return title;
        }
    }

    private static Category tag(String title, String... tags) {
        return new Category(title, List.of(tags), "");
    }

    private static Category words(String title, String query) {
        return new Category(title, List.of(), query);
    }

    private static final Map<ContentType, List<Category>> CATEGORIES = Map.of(
            ContentType.MOD, List.of(tag("Todos"), tag("Rendimiento", "optimization"), tag("Utilidades", "utility"),
                    tag("Comunicación", "social"), tag("Decoración", "decoration"), tag("Equipamiento", "equipment"),
                    tag("Gestión", "management"), tag("Aventura", "adventure"), tag("Bibliotecas", "library")),
            ContentType.RESOURCE_PACK, List.of(tag("Todas"), tag("PvP", "combat"), words("BedWars", "bedwars"),
                    words("SkyWars", "skywars"), words("Faithful", "faithful"), tag("Minimalistas", "simplistic"),
                    tag("Realistas", "realistic"), tag("Como el original", "vanilla-like"), tag("Baja resolución", "8x-"),
                    tag("16x", "16x"), tag("32x", "32x"), tag("64x", "64x"), tag("128x", "128x")),
            ContentType.SHADER, List.of(tag("Todos"), tag("Muy ligeros", "potato"), tag("Ligeros", "low"),
                    tag("Equilibrados", "medium"), tag("Exigentes", "high"), tag("Para capturas", "screenshot"),
                    tag("Realistas", "realistic"), tag("Semirrealistas", "semi-realistic"), tag("Fantasía", "fantasy"),
                    tag("Como el original", "vanilla-like")),
            ContentType.MODPACK, List.of(tag("Todos"), tag("Rendimiento", "optimization"), tag("Ligeros", "lightweight"),
                    tag("Combate", "combat"), tag("Multijugador", "multiplayer"), tag("Aventura", "adventure"),
                    tag("Técnicos", "technology")));

    private final HubPage hub;
    private final MainWindow window;

    HubCatalog(HubPage hub) {
        this.hub = hub;
        this.window = hub.window;
    }

    // --- Descubrir

    Region discover() {
        if (window.hubProject != null) {
            return details(window.hubProject);
        }
        if (hub.version == null) {
            return Ui.paragraph(hub.unavailable(ContentType.MOD), "muted");
        }
        VBox sections = new VBox(Ui.L);
        sections.getChildren().add(highlights("Texturas para PvP", ContentType.RESOURCE_PACK, List.of("combat")));
        if (hub.version.fabric()) {
            sections.getChildren().addAll(highlights("Mods útiles", ContentType.MOD, List.of("utility")),
                    highlights("Shaders ligeros", ContentType.SHADER, List.of("low")),
                    highlights("Modpacks", ContentType.MODPACK, List.of()));
        }
        return sections;
    }

    private Node highlights(String title, ContentType type, List<String> tags) {
        VBox rows = new VBox(Ui.label("Buscando…", "muted"));
        window.run(() -> window.services.modrinth.search("", type, tags, hub.version.id(), Sort.DOWNLOADS, 0), results -> {
            rows.getChildren().clear();
            results.projects().stream().limit(3).forEach(p -> rows.getChildren().add(row(p)));
            if (results.projects().isEmpty()) {
                rows.getChildren().add(Ui.label("No hay nada para Minecraft " + hub.version + ".", "muted"));
            }
        }, e -> offline(rows, e));
        return new VBox(Ui.S, Ui.row(Ui.label(title, "section"), Ui.spacer(),
                Ui.button("Ver más", () -> hub.open(HubPage.Tab.of(type)), "quiet")), rows);
    }

    private static void offline(VBox target, Exception e) {
        target.getChildren().setAll(Ui.paragraph("No se puede consultar Modrinth ahora. Lo que ya tienes instalado sigue "
                + "funcionando. " + e.getMessage(), "muted"));
    }

    // --- Búsqueda

    Region search(ContentType type) {
        if (window.hubProject != null && window.hubProject.type() == type) {
            return details(window.hubProject);
        }
        String reason = hub.unavailable(type);
        if (reason != null) {
            return Ui.paragraph(reason, "muted");
        }
        TextField text = new TextField();
        text.setPromptText("Buscar en Modrinth");
        HBox.setHgrow(text, Priority.ALWAYS);
        ComboBox<Category> category = new ComboBox<>();
        category.getItems().setAll(CATEGORIES.get(type));
        category.setValue(category.getItems().getFirst());
        ComboBox<String> sort = new ComboBox<>();
        sort.getItems().setAll("Más relevantes", "Más descargados", "Más seguidos", "Actualizados", "Nuevos");
        sort.getSelectionModel().select(Sort.DOWNLOADS.ordinal());

        VBox rows = new VBox();
        Label summary = Ui.label("", "muted", "small");
        Button more = Ui.button("Cargar más", () -> { });
        more.setVisible(false);
        int[] request = {0}; // descarta las respuestas de búsquedas anteriores
        Runnable[] load = new Runnable[1];
        int[] offset = {0};
        load[0] = () -> {
            int current = ++request[0];
            Category chosen = category.getValue();
            String query = (text.getText().strip() + " " + chosen.query()).strip();
            Sort order = Sort.values()[sort.getSelectionModel().getSelectedIndex()];
            int from = offset[0];
            more.setDisable(true);
            if (from == 0) {
                summary.setText("Buscando…");
            }
            window.run(() -> window.services.modrinth.search(query, type, chosen.tags(), hub.version.id(), order, from),
                    results -> {
                        if (current == request[0]) {
                            fill(rows, summary, more, results, from);
                        }
                    }, e -> {
                        if (current == request[0]) {
                            summary.setText("");
                            more.setVisible(false);
                            offline(rows, e);
                        }
                    });
        };
        Runnable restart = () -> {
            offset[0] = 0;
            load[0].run();
        };
        more.setOnAction(e -> {
            offset[0] += Modrinth.PAGE_SIZE;
            load[0].run();
        });
        text.setOnAction(e -> restart.run());
        category.setOnAction(e -> restart.run());
        sort.setOnAction(e -> restart.run());
        restart.run();
        return new VBox(Ui.M, Ui.row(text, category, sort, Ui.button("Buscar", restart, "primary")), summary, rows, more);
    }

    private void fill(VBox rows, Label summary, Button more, Results results, int from) {
        if (from == 0) {
            rows.getChildren().clear();
        }
        results.projects().forEach(p -> rows.getChildren().add(row(p)));
        summary.setText(results.total() == 0 ? "No hay resultados para Minecraft " + hub.version + "."
                : "%,d resultados compatibles con Minecraft %s".formatted(results.total(), hub.version));
        more.setDisable(false);
        more.setVisible(rows.getChildren().size() < results.total());
    }

    private Node row(Project project) {
        Label title = Ui.label(project.title(), "strong");
        Label author = Ui.label(project.author().isEmpty() ? "" : "de " + project.author(), "muted", "small");
        Label description = Ui.label(project.description(), "muted");
        Label facts = Ui.label("%s descargas   ·   Actualizado el %s   ·   %s".formatted(count(project.downloads()),
                date(project.updated()), project.license()), "muted", "small");
        VBox text = new VBox(2, Ui.row(title, author), description, facts);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = Ui.row(icon(project, ICON), text, installButton(project));
        row.setSpacing(Ui.M);
        row.getStyleClass().add("content-row");
        row.setOnMouseClicked(e -> show(project));
        title.setMinWidth(Region.USE_PREF_SIZE);
        return row;
    }

    private Node icon(Project project, double size) {
        ImageView image = window.images.view(window, project.icon(), size, size);
        HBox box = new HBox(image);
        box.getStyleClass().add("picture");
        box.setMinSize(size, size);
        box.setMaxSize(size, size);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private Node installButton(Project project) {
        try {
            if (hub.isInstalled(project)) {
                return Ui.button("Instalado", () -> hub.open(HubPage.managed(project) == null
                        ? HubPage.Tab.LIBRARY : HubPage.Tab.PERFORMANCE), "quiet");
            }
        } catch (java.io.IOException e) {
            window.error("No se pudo leer la biblioteca del perfil", e);
        }
        return Ui.button("Instalar", () -> hub.install(project, null));
    }

    private void show(Project project) {
        window.hubProject = project;
        window.show(MainWindow.Page.HUB);
    }

    // --- Ficha

    private Region details(Project project) {
        Label facts = Ui.label("%s descargas   ·   Actualizado el %s".formatted(count(project.downloads()),
                date(project.updated())), "muted", "small");
        VBox heading = new VBox(Ui.XS, Ui.label(project.title(), "lead", "strong"),
                Ui.label("de " + project.author(), "muted"), facts);
        HBox top = Ui.row(icon(project, 72), heading, Ui.spacer(),
                Ui.button("Abrir en Modrinth", () -> window.host.showDocument(project.page()), "quiet"), installButton(project));
        top.setSpacing(Ui.M);

        HBox pictures = new HBox(Ui.S);
        for (String url : project.gallery().stream().limit(8).toList()) {
            pictures.getChildren().add(window.images.view(window, url, 240, 135));
        }
        ScrollPane gallery = new ScrollPane(pictures);
        gallery.getStyleClass().add("gallery");
        gallery.setFitToHeight(true);
        gallery.setMinHeight(150);
        gallery.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        Label license = Ui.label(project.license());
        Label body = Ui.paragraph(project.description());
        VBox versions = new VBox(Ui.label("Consultando…", "muted"));
        window.run(() -> window.services.modrinth.details(project.id()), d -> {
            license.setText(d.license());
            body.setText(description(project, d));
        }, e -> license.setText(project.license()));
        window.run(() -> window.services.modrinth.versions(project.id(), project.type(), hub.version.id()),
                found -> fillVersions(versions, project, found), e -> offline(versions, e));

        VBox view = new VBox(Ui.L, Ui.row(Ui.button("Volver", () -> {
            window.hubProject = null;
            window.show(MainWindow.Page.HUB);
        }, "quiet")), top);
        if (!project.gallery().isEmpty()) {
            view.getChildren().add(gallery);
        }
        view.getChildren().add(new VBox(Ui.section("Descripción", body), Ui.section("Licencia", license),
                Ui.section("Versiones para Minecraft " + hub.version, versions)));
        return view;
    }

    private void fillVersions(VBox target, Project project, List<Version> versions) {
        target.getChildren().clear();
        if (versions.isEmpty()) {
            target.getChildren().add(Ui.label("No hay ninguna.", "muted"));
        }
        for (Version version : versions.stream().limit(SHOWN_VERSIONS).toList()) {
            long needs = version.dependencies().stream().filter(d -> "required".equals(d.type())).count();
            Label number = Ui.label(version.number(), "strong");
            Label facts = Ui.label(date(version.published()) + "   ·   " + Ui.size(version.size())
                    + (needs == 0 ? "" : "   ·   Necesita " + needs + (needs == 1 ? " más" : " más")), "muted", "small");
            HBox row = Ui.row(new VBox(number, facts), version.stable() ? Ui.label("") : Ui.label("Beta", "warning", "small"), Ui.spacer());
            if (project.type() != ContentType.MODPACK && HubPage.managed(project) == null) {
                row.getChildren().add(Ui.button("Instalar esta", () -> hub.install(project, version.id()), "quiet"));
            }
            row.getStyleClass().add("content-row");
            target.getChildren().add(row);
        }
    }

    /** El Markdown del autor como texto corrido: sin imágenes, HTML ni direcciones. */
    static String description(Project project, Details details) {
        String text = (details.body() == null ? "" : details.body()).replaceAll("(?s)<!--.*?-->", "")
                .replaceAll("!\\[[^\\]]*]\\([^)]*\\)", "").replaceAll("\\[([^\\]]*)]\\([^)]*\\)", "$1")
                .replaceAll("(?s)<[^>]{0,2000}>", "").replaceAll("(?m)^\\s*#{1,6}\\s*", "").replaceAll("[*_`]{1,3}", "")
                .replaceAll("(?m)^\\s*[-=|:\\s]{3,}$", "").replaceAll("(?m)^\\s*[-+]\\s+", "•  ").replace("&nbsp;", " ")
                .replace("&amp;", "&").replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").strip();
        if (text.length() > MAX_DESCRIPTION) {
            text = text.substring(0, MAX_DESCRIPTION).strip() + "…\n\nEl texto completo está en Modrinth.";
        }
        return text.isEmpty() ? project.description() : project.description() + "\n\n" + text;
    }

    static String count(long value) {
        return value >= 1_000_000 ? "%.1f M".formatted(value / 1e6) : value >= 1_000 ? value / 1_000 + " mil" : String.valueOf(value);
    }

    /** De ISO 8601 a día/mes/año. */
    static String moment(java.time.Instant instant) {
        return java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(java.time.ZoneId.systemDefault()).format(instant);
    }

    static String date(String iso) {
        return iso != null && iso.length() >= 10 ? iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4) : "?";
    }
}
