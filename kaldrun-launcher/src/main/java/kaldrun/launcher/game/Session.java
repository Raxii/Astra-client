package kaldrun.launcher.game;

/**
 * Identidad con la que se inicia el juego. Sólo procede de {@code account.Accounts}, después de que Minecraft confirme la
 * licencia; nunca se inventa.
 */
public record Session(String playerId, String playerName, String accessToken) {

    /** Lo que recibe el juego cuando no hay sesión: los servidores con cuentas verificadas lo rechazan. */
    private static final String NO_TOKEN = "0";

    /** Para un solo jugador y sin red. Sólo para una cuenta cuya licencia ya se comprobó en este equipo. */
    public static Session offline(String playerId, String playerName) {
        return new Session(playerId, playerName, NO_TOKEN);
    }

    public boolean isOffline() {
        return accessToken.equals(NO_TOKEN);
    }

    @Override
    public String toString() {
        return "Session[" + playerName + "]"; // nunca el token
    }
}
