package kaldrun.launcher.ui;

import kaldrun.launcher.skin.SkinImage;

import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.text.Font;
import kaldrun.launcher.BuildInfo;
import kaldrun.launcher.LocalServer;
import kaldrun.launcher.Services;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.platform.WindowsDesktop;
import kaldrun.launcher.profile.HudMode;
import kaldrun.launcher.profile.Settings.Theme;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Construye cada pantalla en los dos temas y tres tamaños. Deja capturas en build/snapshots. */
class PagesTest {

    /** Área útil de la ventana maximizada: la pantalla menos la barra de título y la de tareas. */
    private static final int[][] SIZES = {{1366, 696}, {1600, 828}, {1920, 1008}};

    private static Services services;
    private static MainWindow window;
    private static Scene scene;

    @BeforeAll
    static void startToolkit() throws Exception {
        AppPaths paths = AppPaths.forCurrentUser("ui");
        paths.createRoot();
        // Lista real de Mojang y Fabric del 1 de enero de 2027, para no depender de la red.
        Path catalog = paths.root().resolve("cache").resolve("versions.json");
        Files.createDirectories(catalog.getParent());
        try (InputStream in = PagesTest.class.getResourceAsStream("versions.json")) {
            Files.copy(in, catalog, StandardCopyOption.REPLACE_EXISTING);
        }
        services = new Services(BuildInfo.load(), paths);
        CompletableFuture<MainWindow> ready = new CompletableFuture<>();
        Platform.setImplicitExit(false); // cerrar la ventana de inicio de sesión no debe apagar JavaFX
        Platform.startup(() -> {
            try {
                MainWindow w = new MainWindow(services, null, null);
                scene = new Scene(w.root(), 1180, 690);
                w.applyTheme();
                ready.complete(w);
            } catch (Throwable t) {
                ready.completeExceptionally(t);
            }
        });
        window = ready.get(30, TimeUnit.SECONDS);
    }

    @AfterAll
    static void stopToolkit() {
        window.close();
        Platform.exit();
    }

    private static <T> T onUi(Callable<T> work) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(work.call());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        return result.get(30, TimeUnit.SECONDS);
    }

    @ParameterizedTest
    @EnumSource(MainWindow.Page.class)
    void everyPageFitsInBothThemes(MainWindow.Page page) throws Exception {
        for (Theme theme : List.of(Theme.LIGHT, Theme.DARK)) {
            onUi(() -> {
                window.setTheme(theme);
                window.show(page);
                return null;
            });
            Thread.sleep(300); // datos en segundo plano
            for (int[] size : SIZES) {
                WritableImage image = snapshot(size[0], size[1]);
                save(image, "%s-%s-%d.png".formatted(page, theme, size[0]).toLowerCase(Locale.ROOT));
                onUi(() -> {
                    assertNoHorizontalScroll(page, size[0]);
                    return null;
                });
            }
        }
    }

    /** Con contenido real de Modrinth si hay conexión; sin ella, cada pestaña debe explicarlo. */
    @ParameterizedTest
    @EnumSource(HubPage.Tab.class)
    void everyHubTabFits(HubPage.Tab tab) throws Exception {
        onUi(() -> {
            window.setTheme(Theme.LIGHT);
            window.hubTab = tab;
            window.show(MainWindow.Page.HUB);
            return null;
        });
        Thread.sleep(2500);
        for (int width : new int[] {980, 1366}) {
            save(snapshot(width, 696), "hub-%s-%d.png".formatted(tab, width).toLowerCase(Locale.ROOT));
            onUi(() -> {
                assertNoHorizontalScroll(MainWindow.Page.HUB, width);
                return null;
            });
        }
    }

    @Test
    void skinLibraryAndEditorFit() throws Exception {
        onUi(() -> {
            SkinImage image = SkinImage.template(false);
            window.skins.create("Diseño de prueba", false, "PvP", image);
            window.skins.create("Otro con un nombre bastante más largo", true, "", SkinImage.template(true));
            return null;
        });
        for (Theme theme : List.of(Theme.LIGHT, Theme.DARK)) {
            onUi(() -> {
                window.setTheme(theme);
                window.show(MainWindow.Page.SKINS);
                return null;
            });
            check("skins-llena-" + theme, 980);
            onUi(() -> {
                window.openStudio(window.skins.all().getFirst());
                return null;
            });
            check("editor-" + theme, 980);
            check("editor-" + theme, 1366);
            onUi(() -> {
                window.closeStudio();
                return null;
            });
        }
    }

    private static void check(String name, int width) throws Exception {
        save(snapshot(width, 696), (name + "-" + width + ".png").toLowerCase(Locale.ROOT));
        onUi(() -> {
            assertNoHorizontalScroll(MainWindow.Page.SKINS, width);
            return null;
        });
    }

    private static WritableImage snapshot(int width, int height) throws Exception {
        return onUi(() -> {
            WritableImage shot = new WritableImage(width, height);
            window.root().resize(width, height);
            window.root().applyCss();
            window.root().layout();
            window.root().snapshot(null, shot);
            return shot;
        });
    }

    private static void assertNoHorizontalScroll(MainWindow.Page page, int width) {
        for (Node node : window.root().lookupAll(".scroll-bar")) {
            assertFalse(node instanceof ScrollBar bar && bar.getOrientation() == Orientation.HORIZONTAL && bar.isVisible()
                    && !bar.getParent().getStyleClass().contains("drawing"), // el lienzo ampliado sí se desplaza
                    page + " necesita desplazamiento horizontal a " + width);
        }
    }

    @Test
    void bundledFontsAreAvailable() throws Exception {
        List<String> families = onUi(Font::getFamilies);
        for (String family : List.of("Inter", "Inter SemiBold", "Inter Display SemiBold", "JetBrains Mono")) {
            assertTrue(families.contains(family), family);
        }
    }

    @Test
    void themeChangesImmediatelyAndIsRemembered() throws Exception {
        onUi(() -> {
            window.setTheme(Theme.DARK);
            assertTrue(scene.getStylesheets().stream().anyMatch(s -> s.endsWith("dark-theme.css")));
            window.setTheme(Theme.LIGHT);
            assertTrue(scene.getStylesheets().stream().noneMatch(s -> s.endsWith("dark-theme.css")));
            window.setTheme(Theme.SYSTEM);
            assertEquals(WindowsDesktop.usesDarkTheme(), window.themes.isDark());
            assertEquals(Theme.SYSTEM, new Services(services.info, services.paths).settings().theme());
            return null;
        });
    }

    @Test
    void navigationCollapses() throws Exception {
        onUi(() -> {
            window.show(MainWindow.Page.HOME);
            button("Contraer").fire();
            assertTrue(services.settings().compactNavigation());
            window.root().snapshot(null, null);
            button("Contraer").fire();
            assertFalse(services.settings().compactNavigation());
            return null;
        });
    }

    @Test
    void playingNeedsAnAccount() throws Exception {
        onUi(() -> {
            window.show(MainWindow.Page.HOME);
            window.root().snapshot(null, null);
            assertTrue(button("Jugar").isDisabled());
            assertTrue(button("Reparar").isDisabled());
            assertFalse(button("Conectar cuenta").isDisabled());
            assertFalse(button("Cambiar versión").isDisabled());
            assertTrue(window.root().lookupAll(".label").stream().map(Labeled.class::cast)
                    .anyMatch(l -> l.getText().equals("Conecta tu cuenta para jugar")));
            return null;
        });
    }

    @Test
    void homeShowsTheCodeWhileSigningIn() throws Exception {
        onUi(() -> {
            window.show(MainWindow.Page.HOME);
            window.signingIn.set(true);
            window.signInHint.set("Entra en el navegador. Código: WWWWWWWW");
            return null;
        });
        try {
            save(snapshot(1366, 696), "home-signing-in.png");
            onUi(() -> {
                assertTrue(button("Conectar cuenta").isDisabled());
                assertTrue(button("Cancelar").isVisible());
                return null;
            });
        } finally {
            onUi(() -> {
                window.signingIn.set(false);
                return null;
            });
        }
    }

    /** Con el WebView2 de este equipo y una página local. */
    @Test
    void loginWindowReturnsTheFinalAddress() throws Exception {
        try (LocalServer server = new LocalServer()) {
            server.answer("/entrar", 200, "<!doctype html><script>location.href = '/fin?code=abc'</script>");
            server.answer("/fin", 200, "<!doctype html><script>fetch('/mostrada')</script>");
            URI answer = CompletableFuture.supplyAsync(() -> {
                try {
                    return LoginWindow.open(null, false, services.paths.root().resolve("webview2"),
                            URI.create(server.url("/entrar")), URI.create(server.url("/fin")));
                } catch (LoginWindow.UnavailableException e) {
                    return null;
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }).get(40, TimeUnit.SECONDS);
            assumeTrue(answer != null, "este equipo no tiene WebView2");
            assertEquals(server.url("/fin?code=abc"), answer.toString());
            Thread.sleep(300); // Edge puede haberla pedido antes de detenerla, pero no debe llegar a ejecutarse
            assertTrue(server.requests.stream().noneMatch(r -> r.path().equals("/mostrada")), "la página final no se muestra");
        }
    }

    @Test
    void choosingVersionUpdatesHome() throws Exception {
        onUi(() -> {
            services.profiles.useVersion(services.catalog.find("1.20.1").orElseThrow());
            window.show(MainWindow.Page.HOME);
            window.root().snapshot(null, null);
            assertEquals("1.20.1", ((Labeled) window.root().lookup(".display")).getText());
            return null;
        });
    }

    @Test
    void modeCardsChooseTheHudOfTheProfile() throws Exception {
        onUi(() -> {
            services.profiles.useVersion(services.catalog.find("1.21.1").orElseThrow());
            Path folder = services.paths.profile(services.profiles.selected().id());
            window.show(MainWindow.Page.HOME);
            mode("SkyWars").fire();
            assertEquals(HudMode.SKYWARS, HudMode.read(folder));
            assertTrue(mode("SkyWars").isSelected());
            mode("SkyWars").fire();
            assertEquals(HudMode.GENERAL, HudMode.read(folder));
            return null;
        });
    }

    private static ToggleButton mode(String name) {
        window.root().snapshot(null, null);
        return window.root().lookupAll(".mode").stream().map(ToggleButton.class::cast)
                .filter(b -> b.getAccessibleText().startsWith(name)).findFirst().orElseThrow();
    }

    /** El tamaño mínimo de la ventana y una elección hecha. */
    @Test
    void homeFitsInTheSmallestWindow() throws Exception {
        onUi(() -> {
            services.profiles.useVersion(services.catalog.find("1.21.1").orElseThrow());
            HudMode.BEDWARS.select(services.paths.profile(services.profiles.selected().id()));
            window.setTheme(Theme.LIGHT);
            window.show(MainWindow.Page.HOME);
            return null;
        });
        Thread.sleep(300);
        save(snapshot(964, 601), "home-minima.png");
        onUi(() -> {
            assertNoHorizontalScroll(MainWindow.Page.HOME, 964);
            return null;
        });
    }

    private static Button button(String text) {
        return window.root().lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }

    private static void save(WritableImage image, String name) throws Exception {
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                row[x] = image.getPixelReader().getArgb(x, y);
            }
            out.setRGB(0, y, w, 1, row, 0, w);
        }
        Path file = Path.of(System.getProperty("kaldrun.snapshotDir")).resolve(name);
        Files.createDirectories(file.getParent());
        ImageIO.write(out, "png", file.toFile());
    }
}
