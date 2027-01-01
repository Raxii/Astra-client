package kaldrun.launcher.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import kaldrun.launcher.Services;
import kaldrun.launcher.game.JavaRuntimes;
import kaldrun.launcher.profile.Settings.AfterLaunch;
import kaldrun.launcher.profile.Settings.Theme;

import java.util.stream.Collectors;

/** Preferencias, archivos instalados e información del producto. */
final class SettingsPage {

    private final MainWindow window;
    private final Services services;

    SettingsPage(MainWindow window) {
        this.window = window;
        this.services = window.services;
    }

    Region view() {
        Label size = Ui.label("Calculando el espacio…");
        window.run(services.installer::gameFilesSize, bytes -> size.setText(bytes == 0 ? "No hay nada descargado."
                : "Minecraft y Java ocupan " + Ui.size(bytes) + ", sin contar los perfiles."),
                e -> size.setText("No se pudo calcular el espacio."));
        Button remove = Ui.button("Borrar archivos del juego", this::removeGameFiles, "danger");
        remove.disableProperty().bind(window.game.busy);

        String runtimes = JavaRuntimes.MANAGED.stream().filter(services.installer.runtimes()::isInstalled)
                .map(major -> "Java " + major).collect(Collectors.joining(", "));

        return Ui.page("Ajustes", "Todo se guarda en una sola carpeta, separada de tu Minecraft habitual.", new VBox(
                Ui.section("Apariencia", Ui.segmented(Theme.values(), services.settings().theme(),
                        MainWindow::themeName, null, window::setTheme)),
                Ui.section("Al abrir Minecraft", Ui.segmented(AfterLaunch.values(), services.settings().afterLaunch(),
                        SettingsPage::name, null, choice -> window.save(services.settings().withAfterLaunch(choice))),
                        Ui.paragraph("Se aplica cuando aparece la ventana del juego. Cerrar el launcher libera memoria y "
                                + "no afecta a la partida.", "muted", "small")),
                Ui.section("Java", Ui.label(runtimes.isEmpty() ? "Todavía no se ha descargado ninguno."
                                : "Descargados: " + runtimes),
                        Ui.paragraph("Cada versión usa el que necesita. No se usa ni se cambia el Java de Windows.", "muted", "small")),
                Ui.section("Almacenamiento", size, Ui.paragraph(services.paths.root().toString(), "mono", "muted", "small"),
                        Ui.row(Ui.button("Abrir carpeta", () -> window.openFolder(services.paths.root())), remove)),
                Ui.section("Privacidad", Ui.paragraph("El launcher no recoge estadísticas ni datos de uso, y no lee ni guarda tu contraseña. Recuerda tu cuenta cifrada en este equipo hasta que cierres la sesión."
                                + ""),
                        Ui.paragraph("Sólo se conecta a Mojang, Fabric y Adoptium para las versiones del juego, y a Modrinth para el Hub y los mods de "
                                + "rendimiento. Si conectas tu cuenta, también a Microsoft, Xbox y Minecraft."
                                + " Tus skins no se envían a ningún sitio.", "muted", "small")),
                Ui.section("Registros", Ui.label("Útiles si algo falla."),
                        Ui.row(Ui.button("Ver registros", () -> window.show(MainWindow.Page.LOGS)))),
                Ui.section("Acerca de", Ui.paragraph(services.info.productName() + " " + services.info.launcherVersion()
                                + ". Código abierto con licencia MIT, gratuito y sin publicidad."),
                        Ui.paragraph("Este es un proyecto independiente. No está afiliado, patrocinado ni aprobado por "
                                + "Mojang Studios o Microsoft."),
                        Ui.paragraph("NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR "
                                + "MICROSOFT.", "muted", "small"),
                        Ui.paragraph("Usa OpenJFX, Gson, JNA, TwelveMonkeys ImageIO, WebView2Loader, Inter y JetBrains Mono. Java "
                                + System.getProperty("java.version") + ", JavaFX "
                                + System.getProperty("javafx.runtime.version") + ".", "muted", "small"))));
    }

    private static String name(AfterLaunch choice) {
        return switch (choice) {
            case CLOSE -> "Cerrar el launcher";
            case MINIMIZE -> "Minimizarlo";
            case KEEP_OPEN -> "Dejarlo abierto";
        };
    }

    private void removeGameFiles() {
        if (!window.confirm("¿Borrar los archivos del juego?", "Se borrarán las versiones de Minecraft y Java "
                + "descargadas. Tus perfiles y mundos se conservan. Habrá que descargarlo todo para volver a jugar.",
                "Borrar archivos")) {
            return;
        }
        window.run(services.installer::removeGameFiles, report -> {
            if (!report.complete()) {
                window.message(Alert.AlertType.WARNING, "No se pudo borrar todo", ProfilesPage.describe(report));
            }
            window.refresh(MainWindow.Page.SETTINGS);
        }, e -> window.error("No se pudieron borrar los archivos", e));
    }
}
