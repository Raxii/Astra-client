package kaldrun.launcher;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/** Identidad y versiones, generadas por Gradle a partir de {@code gradle.properties}. */
public record BuildInfo(String productName, String productDir, String launcherVersion, String fabricLoader) {

    public static BuildInfo load() {
        Properties p = new Properties();
        try (var in = BuildInfo.class.getResourceAsStream("build-info.properties")) {
            if (in == null) {
                throw new IllegalStateException("Falta build-info.properties en el JAR del launcher");
            }
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new BuildInfo(required(p, "product.name"), required(p, "product.dir"),
                required(p, "launcher.version"), required(p, "fabric.loader"));
    }

    private static String required(Properties p, String key) {
        String value = p.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Falta la propiedad " + key);
        }
        return value;
    }
}
