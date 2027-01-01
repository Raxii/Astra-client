package kaldrun.launcher.game;

/**
 * Versión oficial de Minecraft: Java Edition.
 *
 * @param released fecha de publicación, {@code aaaa-mm-dd}
 * @param fabric   si Fabric publica un cargador para ella
 */
public record GameVersion(String id, String released, boolean fabric) {

    public GameVersion {
        requireValidId(id);
    }

    /** El identificador forma parte de rutas y URL. */
    public static String requireValidId(String id) {
        if (id == null || !id.matches("[0-9A-Za-z][0-9A-Za-z._-]{0,31}") || id.contains("..")) {
            throw new IllegalArgumentException("Versión de Minecraft no válida: " + id);
        }
        return id;
    }

    /** Desde la 1.13, que necesita bastante más memoria. */
    public boolean modern() {
        return released.compareTo("2018-07-18") >= 0;
    }

    /** Sólo las versiones para las que se ha compilado el mod. */
    public boolean kaldrun() {
        return ClientMod.isCompiledFor(id);
    }

    @Override
    public String toString() {
        return id;
    }
}
