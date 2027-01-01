package kaldrun.launcher.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * Única fuente de rutas de la aplicación. Todo lo que escriba el launcher debe colgar de
 * {@link #root()}, que siempre es hijo directo de {@code %LOCALAPPDATA%}.
 */
public final class AppPaths {

    /** Prueba de que la carpeta la creó esta aplicación; sin ella {@link DataCleaner} no borra nada. */
    static final String MARKER_NAME = ".kaldrun-owned";

    // Empieza y termina en alfanumérico: descarta "", ".", "..", separadores, "C:" y puntos o
    // espacios finales, que Windows elimina en silencio y cambiarían la carpeta de destino.
    private static final Pattern PRODUCT_DIR = Pattern.compile("[A-Za-z0-9](?:[A-Za-z0-9 ._-]{0,62}[A-Za-z0-9])?");

    private final Path root;

    private AppPaths(Path root) {
        this.root = root;
    }

    public static AppPaths forCurrentUser(String productDir) {
        return of(System.getenv("LOCALAPPDATA"), productDir);
    }

    static AppPaths of(String localAppData, String productDir) {
        if (localAppData == null || localAppData.isBlank()) {
            throw new IllegalStateException("La variable LOCALAPPDATA no está definida");
        }
        if (productDir == null || !PRODUCT_DIR.matcher(productDir).matches()) {
            throw new IllegalArgumentException("Nombre de carpeta de producto no válido: " + productDir);
        }
        Path base;
        try {
            base = Path.of(localAppData);
        } catch (InvalidPathException e) {
            throw new IllegalStateException("LOCALAPPDATA no es una ruta válida: " + localAppData, e);
        }
        if (!base.isAbsolute()) {
            throw new IllegalStateException("LOCALAPPDATA no es una ruta absoluta: " + localAppData);
        }
        return new AppPaths(base.normalize().resolve(productDir));
    }

    public Path root() {
        return root;
    }

    public Path javafxCache() {
        return root.resolve("cache").resolve("javafx");
    }

    public Path config() {
        return root.resolve("config");
    }

    public Path logs() {
        return root.resolve("logs");
    }

    public Path temp() {
        return root.resolve("temp");
    }

    /** Runtimes de Java propios; nunca se usa ni se modifica el Java del sistema. */
    public Path runtimes() {
        return root.resolve("runtime");
    }

    /** Directorio de juego aislado, independiente de {@code .minecraft}. */
    public Path game() {
        return root.resolve("Game");
    }

    /** Mundos, mods, capturas y opciones de un perfil. */
    public Path profile(String profileId) {
        return inside(game().resolve("profiles"), profileId);
    }

    /** Resuelve {@code relative}, que puede venir de la red, garantizando que no sale de {@code base}. */
    public static Path inside(Path base, String relative) {
        Path normalBase = base.normalize();
        Path resolved;
        try {
            resolved = normalBase.resolve(relative).normalize();
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("Ruta no válida: " + relative, e);
        }
        if (!resolved.startsWith(normalBase) || resolved.equals(normalBase)) {
            throw new IllegalArgumentException("Ruta fuera de la carpeta permitida: " + relative);
        }
        return resolved;
    }

    /** Cierto si la carpeta la creó este programa y, por tanto, se puede borrar. */
    public boolean isOwned() {
        return Files.isRegularFile(marker(), LinkOption.NOFOLLOW_LINKS);
    }

    /**
     * Conserva los datos guardados con un nombre anterior del programa: renombra su carpeta si aún no hay una nueva.
     * Si está en uso falla sin tocar nada, porque empezar con una carpeta vacía ocultaría los mundos del usuario.
     */
    public void adopt(AppPaths previous) throws IOException {
        if (Files.exists(root, LinkOption.NOFOLLOW_LINKS) || !previous.isOwned()) {
            return;
        }
        try {
            Files.move(previous.root, root);
        } catch (IOException e) {
            throw new IOException("Cierra Minecraft y " + previous.root.getFileName()
                    + ", el nombre anterior del programa, y vuelve a intentarlo.", e);
        }
    }

    Path marker() {
        return root.resolve(MARKER_NAME);
    }

    /**
     * Crea la carpeta de datos y su marca de propiedad. Si ya existe una carpeta ajena con el mismo
     * nombre y contenido, falla en vez de apropiársela: más tarde se borraría al desinstalar.
     */
    public void createRoot() throws IOException {
        if (Files.isRegularFile(marker(), LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        Files.createDirectories(root);
        try (var entries = Files.list(root)) {
            if (entries.findAny().isPresent()) {
                throw new IOException("La carpeta " + root + " ya existe y no pertenece a esta aplicación");
            }
        }
        Files.createFile(marker());
    }
}
