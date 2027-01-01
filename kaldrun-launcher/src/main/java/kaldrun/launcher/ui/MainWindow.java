package kaldrun.launcher.ui;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import kaldrun.launcher.Services;
import kaldrun.launcher.content.DownloadQueue;
import kaldrun.launcher.content.Modrinth.Project;
import kaldrun.launcher.platform.WindowsDesktop;
import kaldrun.launcher.skin.SkinStore;
import kaldrun.launcher.profile.Settings;
import kaldrun.launcher.profile.Settings.Theme;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.IntStream;

/** Barra superior, navegación, tareas en segundo plano y diálogos comunes a todas las pantallas. */
public final class MainWindow {

    enum Page {
        HOME("Inicio", Icon.HOME), VERSIONS("Versiones", Icon.VERSIONS), HUB("Hub", Icon.HUB),
        PERFORMANCE("Rendimiento", Icon.PERFORMANCE), SKINS("Skins", Icon.SKINS),
        COSMETICS("Cosméticos", Icon.COSMETICS), PROFILES("Perfiles", Icon.PROFILES),
        SETTINGS("Ajustes", Icon.SETTINGS),
        /** Se abre desde Ajustes. */
        LOGS("Registros", null);

        final String title;
        final Icon icon;

        Page(String title, Icon icon) {
            this.title = title;
            this.icon = icon;
        }
    }

    /** Operación que puede fallar con una excepción comprobada. */
    interface Work<T> {
        T run() throws Exception;
    }

    private static final Logger LOG = Logger.getLogger("kaldrun.ui");
    private static final String SIGNED_OUT = "AZKERON no lee ni guarda tu contraseña.";

    final Services services;
    final HostServices host;
    final GameSession game;
    final BooleanProperty signingIn = new SimpleBooleanProperty();
    final StringProperty signInHint = new SimpleStringProperty(SIGNED_OUT);
    final ThemeManager themes;
    final RemoteImages images;
    /** Estado del Hub entre una visita y otra. */
    HubPage.Tab hubTab = HubPage.Tab.DISCOVER;
    Project hubProject;
    final SkinStore skins;
    final MinecraftSkin minecraftSkin = new MinecraftSkin(this);
    /** Skin abierta en el editor, o nulo si se ve la biblioteca. */
    private SkinStudio studio;
    private final Label notice = Ui.label("", "notice");
    private final PauseTransition noticeTime = new PauseTransition(Duration.seconds(4));
    private final Stage stage;
    private final BorderPane frame = new BorderPane();
    private final StackPane root = new StackPane(frame);
    private final Map<Page, ToggleButton> tabs = new EnumMap<>(Page.class);
    private final ExecutorService background = Executors.newVirtualThreadPerTaskExecutor();
    private Page current;
    private volatile Thread signInThread;

    public MainWindow(Services services, HostServices host, Stage stage) {
        this.services = services;
        this.host = host;
        this.stage = stage;
        this.game = new GameSession(this);
        this.themes = new ThemeManager(root);
        this.images = new RemoteImages(services.downloader);
        this.skins = services.skins;
        notice.setVisible(false);
        notice.setMouseTransparent(true);
        StackPane.setAlignment(notice, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(notice, new Insets(Ui.L));
        noticeTime.setOnFinished(e -> notice.setVisible(false));
        root.getChildren().add(notice);
        services.downloads.onFinished(job -> Platform.runLater(() -> downloadFinished(job)));
        frame.setTop(topBar());
        frame.setLeft(navigation());
        show(Page.HOME);
    }

    public Parent root() {
        return root;
    }

    /** Iconos de la ventana y la barra de tareas. */
    public static List<Image> icons() {
        return IntStream.of(16, 20, 24, 32, 40, 48, 64, 256).mapToObj(Logo::icon).toList();
    }

    /** Requiere que {@link #root()} ya esté en una escena. */
    public void applyTheme() {
        themes.set(services.settings().theme());
    }

    public void shown() {
        WindowsDesktop.setDarkTitleBars(themes.isDark());
        run(() -> {
            services.catalog.refresh();
            return null;
        }, done -> refresh(Page.VERSIONS), e -> LOG.log(Level.INFO, "Se usa la lista de versiones guardada", e));
    }

    private HBox topBar() {
        Node theme = Ui.segmented(Theme.values(), services.settings().theme(), MainWindow::themeName,
                t -> switch (t) {
                    case LIGHT -> Icon.SUN;
                    case DARK -> Icon.MOON;
                    case SYSTEM -> Icon.SYSTEM;
                }, this::setTheme);

        HBox bar = new HBox(Ui.M, Ui.row(Logo.mark(20), Ui.label(services.info.productName(), "brand"),
                Ui.label(services.info.launcherVersion(), "mono", "muted")), Ui.spacer(), theme);
        bar.getStyleClass().add("top-bar");
        return bar;
    }

    private VBox navigation() {
        boolean compact = services.settings().compactNavigation();
        VBox navigation = new VBox(Ui.XS);
        navigation.getStyleClass().add("navigation");
        if (compact) {
            navigation.getStyleClass().add("compact");
        }
        ToggleGroup group = new ToggleGroup();
        tabs.clear();
        for (Page page : Page.values()) {
            if (page.icon == null) {
                continue;
            }
            if (page == Page.SETTINGS) {
                navigation.getChildren().add(Ui.spacer());
            }
            ToggleButton tab = new ToggleButton(page.title, page.icon.node());
            tab.getStyleClass().add("tab");
            tab.setMaxWidth(Double.MAX_VALUE);
            tab.setToggleGroup(group);
            tab.setSelected(page == current);
            tab.setOnAction(e -> show(page));
            adapt(tab, page.title, compact);
            tabs.put(page, tab);
            navigation.getChildren().add(tab);
        }
        Button toggle = Ui.button("Contraer", () -> {
            save(services.settings().withCompactNavigation(!compact));
            frame.setLeft(navigation());
        }, "tab");
        toggle.setGraphic((compact ? Icon.EXPAND : Icon.COLLAPSE).node());
        toggle.setMaxWidth(Double.MAX_VALUE);
        adapt(toggle, compact ? "Expandir" : "Contraer", compact);
        navigation.getChildren().add(toggle);
        return navigation;
    }

    /** Contraída, la navegación sólo muestra iconos y el texto pasa a ser una ayuda. */
    private static void adapt(javafx.scene.control.ButtonBase tab, String title, boolean compact) {
        if (compact) {
            tab.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            tab.setTooltip(new Tooltip(title));
            tab.setAccessibleText(title);
        }
    }

    static String themeName(Theme theme) {
        return switch (theme) {
            case LIGHT -> "Claro";
            case DARK -> "Oscuro";
            case SYSTEM -> "Según Windows";
        };
    }

    void setTheme(Theme theme) {
        save(services.settings().withTheme(theme));
        themes.set(theme);
        frame.setTop(topBar());
        refresh(Page.SETTINGS);
    }

    void save(Settings settings) {
        attempt("No se pudo guardar el ajuste", () -> {
            services.save(settings);
            return null;
        });
    }

    void show(Page page) {
        boolean changed = page != current;
        current = page;
        ToggleButton tab = tabs.get(page == Page.LOGS ? Page.SETTINGS : page);
        tab.setSelected(true);
        ScrollPane scroll = new ScrollPane(content(page));
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        frame.setCenter(scroll);
        if (changed && stage != null && WindowsDesktop.animationsEnabled()) {
            FadeTransition fade = new FadeTransition(Duration.millis(120), scroll);
            fade.setFromValue(0);
            fade.setToValue(1);
            fade.play();
        }
    }

    /** Vuelve a construir la pantalla visible si es la indicada. */
    void refresh(Page page) {
        if (current == page) {
            show(page);
        }
    }

    void openStudio(SkinStore.Design design) {
        attempt("No se pudo abrir la skin", () -> {
            studio = new SkinStudio(this, design, skins.image(design));
            return null;
        });
        show(Page.SKINS);
    }

    boolean editingSkin() {
        return studio != null;
    }

    void closeStudio() {
        if (studio == null || studio.save()) {
            studio = null;
            show(Page.SKINS);
        }
    }

    /** Aviso breve que no interrumpe. */
    void hubNotice(String text) {
        notice.setText(text);
        notice.setVisible(true);
        noticeTime.playFromStart();
    }

    private void downloadFinished(DownloadQueue.Job job) {
        switch (job.state()) {
            case DONE -> hubNotice(job.title + " está instalado");
            case FAILED -> hubNotice("No se pudo instalar " + job.title + ". Mira Hub, Descargas");
            default -> { }
        }
        if (hubTab != HubPage.Tab.DOWNLOADS) {
            refresh(Page.HUB);
        }
        refresh(Page.PROFILES);
        refresh(Page.PERFORMANCE);
    }

    private Region content(Page page) {
        return switch (page) {
            case HOME -> new HomePage(this).view();
            case VERSIONS -> new VersionsPage(this).view();
            case HUB -> new HubPage(this).view();
            case SKINS -> studio == null ? new SkinsPage(this).view() : studio.page();
            case COSMETICS -> new CosmeticsPage(this).view();
            case PERFORMANCE -> new PerformancePage(this).view();
            case PROFILES -> new ProfilesPage(this).view();
            case SETTINGS -> new SettingsPage(this).view();
            case LOGS -> new LogsPage(this).view();
        };
    }

    /** Abre la ventana de Microsoft o, si este equipo no puede mostrarla, el navegador con un código. */
    void signIn() {
        signingIn.set(true);
        signInHint.set("Entra en la ventana de Microsoft.");
        boolean dark = themes.isDark();
        run(() -> {
            signInThread = Thread.currentThread();
            try {
                services.accounts.signIn((page, answer) -> LoginWindow.open(stage, dark,
                        services.paths.root().resolve("cache").resolve("webview2"), page, answer));
            } catch (LoginWindow.UnavailableException e) {
                LOG.log(Level.WARNING, "Se usa el navegador para iniciar sesión", e);
                services.accounts.signInWithCode(code -> Platform.runLater(() -> {
                    signInHint.set("Entra en el navegador. Código: " + code.code());
                    host.showDocument(code.page().toString());
                }));
            } finally {
                signInThread = null;
            }
            return null;
        }, done -> {
            signInEnded();
            minecraftSkin.forget(); // puede haberla cambiado desde la última vez
            refresh(Page.HOME);
            refresh(Page.SKINS);
        }, e -> {
            signInEnded();
            error("No se pudo iniciar sesión", e);
        });
    }

    private void signInEnded() {
        signingIn.set(false);
        signInHint.set(SIGNED_OUT);
    }

    void cancelSignIn() {
        Thread t = signInThread;
        if (t != null) {
            t.interrupt();
        }
    }

    void signOut() {
        try {
            services.accounts.signOut();
        } catch (IOException e) {
            error("No se pudo borrar la cuenta guardada", e);
        }
        refresh(Page.HOME);
    }

    /** Ejecuta fuera del hilo de interfaz y entrega el resultado en él. */
    <T> void run(Work<T> work, Consumer<T> done, Consumer<Exception> failed) {
        background.execute(() -> {
            try {
                T result = work.run();
                Platform.runLater(() -> done.accept(result));
            } catch (Exception e) {
                Platform.runLater(() -> failed.accept(e));
            }
        });
    }

    /** Guardado breve en disco desde la interfaz. */
    boolean attempt(String what, Work<?> work) {
        try {
            work.run();
            return true;
        } catch (Exception e) {
            error(what, e);
            return false;
        }
    }

    /** Para tareas secundarias cuyo fallo sólo interesa en el registro. */
    void attemptQuietly(Work<?> work) {
        try {
            work.run();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "No se completó una tarea secundaria", e);
        }
    }

    void error(String title, Exception e) {
        if (e instanceof InterruptedIOException) {
            return; // cancelado por el usuario
        }
        LOG.log(Level.WARNING, title, e);
        message(Alert.AlertType.ERROR, title, e.getMessage() == null ? e.toString() : e.getMessage());
    }

    void message(Alert.AlertType type, String title, String text) {
        dialog(new Alert(type, text, ButtonType.OK), title).showAndWait();
    }

    boolean confirm(String title, String text, String action) {
        ButtonType accept = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        return dialog(new Alert(Alert.AlertType.CONFIRMATION, text, accept, cancel), title)
                .showAndWait().filter(accept::equals).isPresent();
    }

    private Alert dialog(Alert alert, String title) {
        alert.initOwner(stage);
        alert.setTitle(services.info.productName());
        alert.setHeaderText(title);
        alert.setGraphic(null);
        DialogPane pane = alert.getDialogPane();
        pane.getScene().getStylesheets().setAll(themes.stylesheets());
        pane.setMinHeight(Region.USE_PREF_SIZE);
        alert.setOnShown(e -> WindowsDesktop.setDarkTitleBars(themes.isDark()));
        return alert;
    }

    void openFolder(Path folder) {
        attempt("No se pudo abrir la carpeta", () -> {
            Files.createDirectories(folder);
            return new ProcessBuilder("explorer.exe", folder.toString()).start();
        });
    }

    void setMinimized(boolean minimized) {
        stage.setIconified(minimized);
    }

    /** Cierra sólo el launcher: Minecraft es un proceso aparte y sigue abierto. */
    public void close() {
        themes.stop();
        if (studio != null) {
            studio.save();
        }
        services.downloads.close();
        background.shutdownNow();
    }
}
