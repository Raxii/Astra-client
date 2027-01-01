package kaldrun.common.ui;

import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudCanvas;
import kaldrun.common.hud.Texts;

/** Lo que las pantallas necesitan del juego. */
public interface UiHost extends Texts {

    void open(UiScreen screen);

    void close();

    GameView game();

    /** Valores de ejemplo para colocar elementos que ahora no tienen nada que mostrar. */
    GameView sample();

    kaldrun.common.video.VideoSettings video();

    /** Si el equipo tiene recursos justos, para elegir los ajustes gráficos. */
    boolean lowEnd();

    /** Si hay un mundo abierto. */
    boolean inWorld();

    /** Cada dato con su nombre traducido, en el orden en que se muestra. Sólo los que se pueden medir de verdad. */
    java.util.Map<String, String> system();

    /** Nombre y versión de los mods cargados, sin sus bibliotecas internas. */
    java.util.List<String> mods();

    String clipboard();

    void setClipboard(String text);

    /** Dibuja al propio jugador de cuerpo entero. @param yaw giro en grados; 0 lo muestra de frente */
    void player(HudCanvas canvas, int x, int y, int width, int height, float yaw);

    void playEmote(kaldrun.common.emote.Emote emote);

    void warn(String message, Exception cause);
}
