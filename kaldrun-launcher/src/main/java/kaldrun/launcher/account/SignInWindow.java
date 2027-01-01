package kaldrun.launcher.account;

import java.io.IOException;
import java.net.URI;

/** Ventana donde el jugador entra con su cuenta. */
@FunctionalInterface
public interface SignInWindow {

    /** Muestra {@code page} y espera a que lleve a {@code answer}; devuelve esa dirección completa. */
    URI open(URI page, URI answer) throws IOException;
}
