package kaldrun.launcher.net;

/** Recibe el avance de una operación larga. Puede llamarse desde cualquier hilo. */
@FunctionalInterface
public interface Progress {

    /** @param total cero si todavía no se conoce */
    void update(String stage, long done, long total);
}
