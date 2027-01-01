/** Aplicación de escritorio. No depende de ningún módulo del cliente de Minecraft. */
module kaldrun.launcher {
    requires javafx.controls;
    requires com.google.gson;
    requires com.sun.jna;
    requires com.sun.jna.platform;
    requires java.desktop;
    requires java.logging;
    requires java.net.http;
    requires jdk.management;

    // JavaFX instancia LauncherApp por reflexión.
    exports kaldrun.launcher to javafx.graphics;

    // Windows llama a funciones nuestras a través de JNA (WebView2).
    opens kaldrun.launcher.platform to com.sun.jna;

    // Registros que Gson lee y escribe.
    opens kaldrun.launcher.content to com.google.gson;
    opens kaldrun.launcher.game to com.google.gson;
    opens kaldrun.launcher.performance to com.google.gson;
    opens kaldrun.launcher.profile to com.google.gson;
    opens kaldrun.launcher.skin to com.google.gson;
}
