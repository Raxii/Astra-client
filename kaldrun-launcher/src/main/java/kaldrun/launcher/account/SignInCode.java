package kaldrun.launcher.account;

import java.net.URI;

/** Página donde el jugador entra con su cuenta y el código que la enlaza con este launcher. La página ya lo lleva puesto. */
public record SignInCode(URI page, String code) {
}
