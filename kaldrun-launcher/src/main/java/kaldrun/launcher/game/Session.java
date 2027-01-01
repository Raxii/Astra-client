package kaldrun.launcher.game;

/**
 * Identidad con la que se inicia el juego. Sólo procede de {@code account.Accounts}, después de que Minecraft confirme la
 * licencia; nunca se inventa.
 */
public record Session(String playerId, String playerName, String accessToken) {

    @Override
    public String toString() {
        return "Session[" + playerName + "]"; // nunca el token
    }
}
