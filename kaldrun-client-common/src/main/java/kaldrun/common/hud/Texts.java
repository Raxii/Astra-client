package kaldrun.common.hud;

/** Textos en el idioma del juego. */
@FunctionalInterface
public interface Texts {

    String get(String key, Object... arguments);
}
