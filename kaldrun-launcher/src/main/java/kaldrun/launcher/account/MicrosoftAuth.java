package kaldrun.launcher.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import kaldrun.launcher.game.Session;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Inicio de sesión de NorteStudios, portado a Java: la cadena Microsoft, Xbox Live, XSTS y Minecraft de su biblioteca
 * <a href="https://github.com/Hanro50/MSMC">MSMC</a> 5.0.5 (MIT, © 2021 Hanro; {@code auth.js}, {@code xbox.js} y {@code minecraft.js})
 * y la comprobación de licencia de su {@code electron/main.cjs}. Diferencias en docs/AUTENTICACION.md.
 */
final class MicrosoftAuth {

    /** Sesión con licencia comprobada, momento en que caduca y token para renovarla, que puede faltar. */
    record Login(Session session, Instant expires, String refreshToken) {
    }

    /** El del Minecraft Launcher oficial, igual que en MSMC. No admite volver por {@code localhost}. */
    private static final String CLIENT_ID = "00000000402b5328";
    private static final String SCOPE = "XboxLive.signin offline_access"; // offline_access permite recordar la cuenta

    private final HttpClient http;
    private final AuthEndpoints endpoints;

    MicrosoftAuth(HttpClient http, AuthEndpoints endpoints) {
        this.http = http;
        this.endpoints = endpoints;
    }

    /** {@code createLink} y {@code launch}: se entra en una ventana propia, que devuelve la dirección final con el código. */
    Login signIn(SignInWindow window) throws IOException, AuthException {
        URI answer = window.open(URI.create(endpoints.authorize() + "?" + form(Map.of("client_id", CLIENT_ID, "response_type", "code",
                "redirect_uri", endpoints.answer(), "scope", SCOPE, "prompt", "select_account"))), URI.create(endpoints.answer()));
        Map<String, String> values = query(answer);
        if (!values.containsKey("code")) {
            throw new AuthException("access_denied".equals(values.get("error")) ? "Has cancelado el inicio de sesión."
                    : "Microsoft no completó el inicio de sesión (" + values.getOrDefault("error_description", values.get("error")) + ").");
        }
        Response token = postForm(endpoints.token(), Map.of("client_id", CLIENT_ID, "grant_type", "authorization_code",
                "code", values.get("code"), "redirect_uri", endpoints.answer()));
        if (token.status() != 200) {
            throw new AuthException("Se ha rechazado la sesión (" + reason(token) + ").");
        }
        return login(token.body(), null);
    }

    private static Map<String, String> query(URI address) {
        Map<String, String> values = new HashMap<>();
        for (String pair : Objects.requireNonNullElse(address.getRawQuery(), "").split("&")) {
            int equals = pair.indexOf('=');
            if (equals > 0) {
                values.put(pair.substring(0, equals), URLDecoder.decode(pair.substring(equals + 1), StandardCharsets.UTF_8));
            }
        }
        return values;
    }

    /** Alternativa con el navegador: pide un código, lo entrega y espera a que se use. Se cancela con una interrupción. */
    Login signInWithCode(Consumer<SignInCode> show) throws IOException, AuthException {
        Response device = postForm(endpoints.deviceCode(),
                Map.of("client_id", CLIENT_ID, "scope", SCOPE, "response_type", "device_code"));
        if (device.status() != 200) {
            throw new AuthException("No se pudo empezar el inicio de sesión (" + reason(device) + ").");
        }
        String code = required(device.body(), "user_code");
        Instant deadline = Instant.now().plusSeconds(Long.parseLong(required(device.body(), "expires_in")));
        long interval = Long.parseLong(required(device.body(), "interval"));
        show.accept(new SignInCode(URI.create(required(device.body(), "verification_uri") + "?otc="
                + URLEncoder.encode(code, StandardCharsets.UTF_8)), code));

        Map<String, String> grant = Map.of("client_id", CLIENT_ID, "grant_type", "urn:ietf:params:oauth:grant-type:device_code",
                "device_code", required(device.body(), "device_code"));
        while (Instant.now().isBefore(deadline)) {
            pause(interval);
            Response token = postForm(endpoints.token(), grant);
            if (token.status() == 200) {
                return login(token.body(), null);
            }
            switch (text(token.body(), "error")) {
                case "authorization_pending" -> { }
                case "slow_down" -> interval += 5;
                case "authorization_declined", "access_denied" -> throw new AuthException("Has cancelado el inicio de sesión.");
                case "expired_token" -> throw expired();
                default -> throw new AuthException("Se ha rechazado la sesión (" + reason(token) + ").");
            }
        }
        throw expired();
    }

    /** {@code refresh}: sesión nueva sin que el jugador vuelva a entrar. */
    Login renew(String refreshToken) throws IOException, AuthException {
        Response token = postForm(endpoints.token(), Map.of("client_id", CLIENT_ID, "scope", SCOPE,
                "grant_type", "refresh_token", "refresh_token", refreshToken));
        if (token.status() == 200) {
            return login(token.body(), refreshToken);
        }
        throw switch (text(token.body(), "error")) {
            case "invalid_grant", "interaction_required" -> signInAgain();
            default -> new AuthException("No se pudo renovar la sesión (" + reason(token) + ").");
        };
    }

    static AuthException signInAgain() {
        return new AuthException("La sesión ha caducado. Vuelve a conectar tu cuenta.", true);
    }

    private static AuthException expired() {
        return new AuthException("El código ha caducado. Vuelve a pulsar Conectar cuenta.");
    }

    private static void pause(long seconds) throws InterruptedIOException {
        try {
            Thread.sleep(Duration.ofSeconds(seconds));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Inicio de sesión cancelado");
        }
    }

    /** {@code _get}: cambia el token de la cuenta por el de Xbox Live. Si no llega otro para renovar, sigue valiendo el anterior. */
    private Login login(JsonObject token, String previousRefresh) throws IOException, AuthException {
        Response xbox = post(endpoints.xboxLive(), """
                {"Properties":{"AuthMethod":"RPS","SiteName":"user.auth.xboxlive.com","RpsTicket":%s},
                 "RelyingParty":"http://auth.xboxlive.com","TokenType":"JWT"}"""
                .formatted(quote("d=" + required(token, "access_token"))));
        if (xbox.status() != 200) {
            throw new AuthException("Xbox Live ha rechazado la sesión (" + reason(xbox) + ").");
        }
        String refresh = token.has("refresh_token") ? required(token, "refresh_token") : previousRefresh;
        return minecraft(xAuth(required(xbox.body(), "Token")), refresh);
    }

    /** {@code xAuth}: autorización de Xbox para los servicios de Minecraft. */
    private String xAuth(String xboxToken) throws IOException, AuthException {
        Response xsts = post(endpoints.xsts(), """
                {"Properties":{"SandboxId":"RETAIL","UserTokens":[%s]},
                 "RelyingParty":"rp://api.minecraftservices.com/","TokenType":"JWT"}"""
                .formatted(quote(xboxToken)));
        if (xsts.status() != 200) {
            throw new AuthException(xstsMessage(text(xsts.body(), "XErr")));
        }
        return "XBL3.0 x=" + userHash(xsts.body()) + ";" + required(xsts.body(), "Token");
    }

    /** {@code getMinecraft} y {@code entitlements}. Sin licencia o sin perfil no hay sesión: no se crea ninguna de demostración. */
    private Login minecraft(String identityToken, String refreshToken) throws IOException, AuthException {
        Response minecraft = post(endpoints.minecraft() + "/authentication/login_with_xbox",
                "{\"identityToken\":%s}".formatted(quote(identityToken)));
        if (minecraft.status() != 200) {
            throw new AuthException("Minecraft ha rechazado la sesión (" + reason(minecraft) + ").");
        }
        String accessToken = required(minecraft.body(), "access_token");
        Instant expires = Instant.now().plusSeconds(Long.parseLong(required(minecraft.body(), "expires_in")));

        Response entitlements = get("/entitlements/mcstore", accessToken);
        if (entitlements.status() != 200) {
            throw new AuthException("No se pudo comprobar la licencia (" + reason(entitlements) + ").");
        }
        if (!ownsJavaEdition(entitlements.body())) {
            throw new AuthException("La cuenta inició sesión, pero no se pudo confirmar una licencia de Minecraft: Java Edition. "
                    + "Comprueba la cuenta y sus permisos.");
        }
        Response profile = get("/minecraft/profile", accessToken);
        if (profile.status() == 404) {
            throw new AuthException("La cuenta tiene licencia, pero aún no ha elegido nombre de jugador. Elígelo en minecraft.net y "
                    + "vuelve a intentarlo.");
        }
        if (profile.status() != 200) {
            throw new AuthException("No se pudo obtener el perfil (" + reason(profile) + ").");
        }
        return new Login(new Session(required(profile.body(), "id"), required(profile.body(), "name"), accessToken), expires,
                refreshToken);
    }

    private static boolean ownsJavaEdition(JsonObject entitlements) {
        JsonArray items = entitlements.getAsJsonArray("items");
        return items != null && items.asList().stream().map(item -> text(item.getAsJsonObject(), "name"))
                .anyMatch(name -> name.equals("game_minecraft") || name.equals("product_minecraft"));
    }

    /** Códigos de {@code xAuth} con los textos de {@code lexicon.js}, en español. */
    private static String xstsMessage(String code) {
        return switch (code) {
            case "2148916227" -> "Esta cuenta está suspendida en Xbox.";
            case "2148916233" -> "Esta cuenta de Microsoft no tiene perfil de Xbox. Créalo en xbox.com e inténtalo de nuevo.";
            case "2148916235" -> "Xbox Live no está disponible en el país de esta cuenta.";
            case "2148916236", "2148916237" -> "La cuenta necesita verificar la edad en xbox.com.";
            case "2148916238" -> "Es una cuenta de menor: un adulto debe añadirla a su grupo familiar de Microsoft.";
            default -> "Xbox ha rechazado la sesión (código " + code + ").";
        };
    }

    private static String userHash(JsonObject xsts) throws IOException {
        try {
            return xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();
        } catch (RuntimeException e) {
            throw new IOException("Respuesta inesperada de Xbox", e);
        }
    }

    private record Response(int status, JsonObject body) {
    }

    private Response post(String uri, String json) throws IOException {
        return send(HttpRequest.newBuilder(URI.create(uri)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)));
    }

    private Response postForm(String uri, Map<String, String> values) throws IOException {
        return send(HttpRequest.newBuilder(URI.create(uri)).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(values))));
    }

    private Response get(String path, String accessToken) throws IOException {
        return send(HttpRequest.newBuilder(URI.create(endpoints.minecraft() + path))
                .header("Authorization", "Bearer " + accessToken).GET());
    }

    /** Los límites de peticiones y los fallos del servidor son temporales, no un rechazo de la cuenta. */
    private Response send(HttpRequest.Builder request) throws IOException {
        HttpResponse<String> response;
        try {
            response = http.send(request.header("Accept", "application/json").timeout(Duration.ofSeconds(30)).build(),
                    HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Operación cancelada");
        } catch (ConnectException | HttpTimeoutException e) {
            throw new IOException("No se pudo comprobar tu cuenta: no hay conexión con Microsoft o Minecraft.", e);
        }
        int status = response.statusCode();
        if (status == 429 || status >= 500) {
            throw new IOException("Servicio no disponible temporalmente (código " + status + ")");
        }
        JsonObject body = new JsonObject();
        try {
            JsonElement parsed = JsonParser.parseString(response.body());
            if (parsed.isJsonObject()) {
                body = parsed.getAsJsonObject();
            }
        } catch (JsonParseException e) {
            if (status == 200) {
                throw new IOException("Respuesta no válida del servicio");
            }
        }
        return new Response(status, body);
    }

    private static String required(JsonObject json, String field) throws IOException {
        if (!json.has(field) || !json.get(field).isJsonPrimitive()) {
            throw new IOException("Falta «" + field + "» en la respuesta de autenticación");
        }
        return json.get(field).getAsString();
    }

    private static String text(JsonObject json, String field) {
        return json.has(field) && json.get(field).isJsonPrimitive() ? json.get(field).getAsString() : "desconocido";
    }

    /** El código y la explicación del propio servicio, sin los datos de diagnóstico que Microsoft añade debajo. */
    private static String reason(Response response) {
        for (String field : List.of("errorMessage", "error_description", "error")) {
            if (response.body().has(field) && !text(response.body(), field).isBlank()) {
                return "código " + response.status() + ": " + firstLine(text(response.body(), field));
            }
        }
        return "código " + response.status();
    }

    private static String firstLine(String message) {
        return message.strip().lines().findFirst().orElse("");
    }

    private static String quote(String value) {
        return new JsonPrimitive(value).toString();
    }

    private static String form(Map<String, String> values) {
        return values.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }
}
