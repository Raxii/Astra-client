package kaldrun.launcher.account;

/** Direcciones del flujo descrito en docs/AUTENTICACION.md. Las pruebas usan un servidor local. */
record AuthEndpoints(String authorize, String answer, String deviceCode, String token, String xboxLive, String xsts, String minecraft) {

    static final AuthEndpoints OFFICIAL = new AuthEndpoints(
            "https://login.live.com/oauth20_authorize.srf",
            "https://login.live.com/oauth20_desktop.srf",
            "https://login.live.com/oauth20_connect.srf",
            "https://login.live.com/oauth20_token.srf",
            "https://user.auth.xboxlive.com/user/authenticate",
            "https://xsts.auth.xboxlive.com/xsts/authorize",
            "https://api.minecraftservices.com");
}
