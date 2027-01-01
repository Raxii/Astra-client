package kaldrun.launcher.game;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Explica por qué se cerró Minecraft a partir de su registro. Las causas proceden de NorteStudios. */
public final class GameExit {

    private static final int TAIL = 128 * 1024;
    private static final Map<Pattern, String> CAUSES = new LinkedHashMap<>();

    static {
        cause("Could not reserve enough space|Invalid maximum heap size|Initial heap size set to a larger value|insufficient memory"
                        + "|OutOfMemoryError|Native memory allocation|paging file is too small",
                "Falta memoria. Cierra otros programas o baja la memoria del perfil.");
        cause("UnsupportedClassVersionError|compiled by a more recent version", "Un mod necesita otra versión de Java.");
        cause("Mod resolution failed|Incompatible mods? (found|set)", "Hay mods incompatibles entre sí o con esta versión. Revisa Hub, Biblioteca.");
        cause("Pixel format not accelerated|Failed to create the GLFW window|GLFW error 6554[23]",
                "La tarjeta gráfica no pudo abrir la ventana. Actualiza su controlador.");
        cause("Could not create the Java Virtual Machine|Could not find or load main class", "Java no pudo iniciar el juego. Prueba Reparar.");
    }

    private GameExit() {
    }

    private static void cause(String pattern, String text) {
        CAUSES.put(Pattern.compile(pattern, Pattern.CASE_INSENSITIVE), text);
    }

    public static String explain(Path log, int code) {
        String cause = "";
        try (RandomAccessFile in = new RandomAccessFile(log.toFile(), "r")) {
            byte[] end = new byte[(int) Math.min(TAIL, in.length())];
            in.seek(in.length() - end.length);
            in.readFully(end);
            cause = cause(new String(end, StandardCharsets.ISO_8859_1));
        } catch (IOException e) {
            // sin registro sólo se conoce el código
        }
        return "Minecraft se cerró con un error (código " + code + "). " + (cause.isEmpty() ? "" : cause + " ")
                + "El detalle está en Ajustes, Registros.";
    }

    /** @return vacío si no se reconoce */
    static String cause(String log) {
        return CAUSES.entrySet().stream().filter(c -> c.getKey().matcher(log).find()).map(Map.Entry::getValue).findFirst().orElse("");
    }
}
