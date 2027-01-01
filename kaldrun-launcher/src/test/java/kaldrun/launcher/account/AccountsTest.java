package kaldrun.launcher.account;

import kaldrun.launcher.LocalServer;
import kaldrun.launcher.game.Session;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Flujo completo contra un servidor local con respuestas de ejemplo. No sustituye a entrar con una cuenta real. */
class AccountsTest {

    private static final String DEVICE = "{\"user_code\":\"ABCD\",\"device_code\":\"dev\",\"verification_uri\":\"https://ejemplo.test/link\","
            + "\"interval\":%d,\"expires_in\":%d}";

    @TempDir
    Path folder;
    private LocalServer server;
    private Accounts accounts;

    @BeforeEach
    void setUp() throws IOException {
        server = new LocalServer();
        server.answer("/device", 200, DEVICE.formatted(0, 900));
        server.answer("/token", 200, "{\"access_token\":\"ms\",\"refresh_token\":\"llave1\"}");
        server.answer("/xbl", 200, "{\"Token\":\"xbl\"}");
        server.answer("/xsts", 200, "{\"Token\":\"xsts\",\"DisplayClaims\":{\"xui\":[{\"uhs\":\"hash\"}]}}");
        server.answer("/mc/authentication/login_with_xbox", 200, "{\"access_token\":\"mc\",\"expires_in\":86400}");
        server.answer("/mc/entitlements/mcstore", 200, "{\"items\":[{\"name\":\"game_minecraft\"}]}");
        server.answer("/mc/minecraft/profile", 200, "{\"id\":\"id1\",\"name\":\"Ana\"}");
        accounts = open();
    }

    /** Como al abrir AZKERON: sólo sabe lo que haya en el disco. */
    private Accounts open() {
        return new Accounts(HttpClient.newHttpClient(), new AuthEndpoints(server.url("/authorize"), server.url("/fin"), server.url("/device"), server.url("/token"),
                server.url("/xbl"), server.url("/xsts"), server.url("/mc")), folder.resolve("account.dat"));
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    @Test
    void waitsForTheBrowserThenSignsInAndOut() throws Exception {
        server.answerFirst("/token", 400, "{\"error\":\"authorization_pending\"}");
        SignInCode[] shown = new SignInCode[1];
        accounts.signInWithCode(code -> shown[0] = code);
        assertEquals(new SignInCode(URI.create("https://ejemplo.test/link?otc=ABCD"), "ABCD"), shown[0]);
        assertEquals(new Session("id1", "Ana", "mc"), accounts.session());

        assertTrue(server.requests.getFirst().body().contains("client_id=00000000402b5328"));
        assertEquals(2, server.requests.stream().filter(r -> r.path().equals("/token") && r.body().contains("device_code=dev")).count());
        assertTrue(server.requests.get(3).body().contains("\"d=ms\""));
        assertTrue(server.requests.get(5).body().contains("XBL3.0 x=hash;xsts"));
        assertEquals("Bearer mc", server.requests.getLast().authorization());

        accounts.signOut();
        assertTrue(accounts.playerName().isEmpty());
    }

    @Test
    void signsInWithTheWindow() throws Exception {
        accounts.signIn((page, answer) -> {
            assertTrue(page.toString().startsWith(server.url("/authorize?")) && page.getQuery().contains("client_id=00000000402b5328"));
            return URI.create(answer + "?code=M.C%2A1&lc=3082");
        });
        assertEquals("Ana", accounts.playerName().orElseThrow());
        String sent = server.requests.getFirst().body();
        assertTrue(sent.contains("grant_type=authorization_code") && sent.contains("code=M.C*1"), sent);
    }

    @Test
    void decliningInTheWindowIsExplained() {
        AuthException e = assertThrows(AuthException.class,
                () -> accounts.signIn((page, answer) -> URI.create(answer + "?error=access_denied")));
        assertTrue(e.getMessage().contains("cancelado"));
        assertTrue(accounts.playerName().isEmpty() && server.requests.isEmpty());
    }

    @Test
    void remembersTheAccountEncryptedAndRenewsItOnlyToPlay() throws Exception {
        accounts.signInWithCode(code -> { });
        String onDisk = Files.readString(folder.resolve("account.dat"), StandardCharsets.ISO_8859_1);
        assertFalse(onDisk.contains("llave1") || onDisk.contains("Ana"));

        server.requests.clear();
        Accounts reopened = open();
        assertEquals("Ana", reopened.playerName().orElseThrow());
        assertEquals("id1", reopened.playerId().orElseThrow());
        assertTrue(server.requests.isEmpty());

        server.answer("/token", 200, "{\"access_token\":\"ms2\",\"refresh_token\":\"llave2\"}");
        assertEquals("mc", reopened.session().accessToken());
        assertTrue(server.requests.getFirst().body().contains("refresh_token=llave1"));
        int sent = server.requests.size();
        reopened.session();
        assertEquals(sent, server.requests.size(), "no renueva una sesión vigente");

        server.requests.clear();
        open().session();
        assertTrue(server.requests.getFirst().body().contains("refresh_token=llave2"), "usa la última llave");

        reopened.signOut();
        assertFalse(Files.exists(folder.resolve("account.dat")));
        assertTrue(open().playerName().isEmpty());
    }

    @Test
    void onlyARejectedKeyForgetsTheAccount() throws Exception {
        accounts.signInWithCode(code -> { });
        Accounts reopened = open();
        server.answer("/token", 503, "");
        assertThrows(IOException.class, reopened::session);
        assertTrue(open().playerName().isPresent(), "un fallo temporal no la olvida");

        server.answer("/token", 400, "{\"error\":\"invalid_grant\"}");
        assertTrue(assertThrows(AuthException.class, reopened::session).getMessage().contains("Vuelve a conectar"));
        assertTrue(reopened.playerName().isEmpty());
        assertTrue(open().playerName().isEmpty());
    }

    @Test
    void withoutNetworkOnlyAVerifiedAccountCanPlay() throws Exception {
        assertThrows(AuthException.class, accounts::sessionToPlay, "sin cuenta no se juega");
        accounts.signIn((page, answer) -> URI.create(answer + "?code=x"));
        assertFalse(accounts.sessionToPlay().isOffline());

        Accounts reopened = open();
        server.answer("/token", 400, "{\"error\":\"invalid_grant\"}");
        Accounts rejected = open();
        assertThrows(AuthException.class, rejected::sessionToPlay, "un rechazo no es falta de red");
        assertThrows(AuthException.class, rejected::sessionToPlay);

        server.close();
        Session offline = reopened.sessionToPlay();
        assertTrue(offline.isOffline());
        assertEquals(Session.offline("id1", "Ana"), offline);
        assertThrows(IOException.class, reopened::session, "para descargar sí hace falta red");
    }

    @Test
    void anAccountWithoutTheGameCannotPlayOffline() {
        server.answer("/mc/entitlements/mcstore", 200, "{\"items\":[]}");
        assertThrows(AuthException.class, () -> accounts.signIn((page, answer) -> URI.create(answer + "?code=x")));
        server.close();
        assertThrows(AuthException.class, accounts::sessionToPlay);
        assertThrows(AuthException.class, () -> open().sessionToPlay());
    }

    @Test
    void aFileFromAnotherComputerIsIgnored() throws Exception {
        Files.writeString(folder.resolve("account.dat"), "no es de este Windows");
        assertTrue(open().playerName().isEmpty());
    }

    @Test
    void expiredSessionIsRenewed() throws Exception {
        server.answer("/mc/authentication/login_with_xbox", 200, "{\"access_token\":\"viejo\",\"expires_in\":0}");
        accounts.signInWithCode(code -> { });
        server.answer("/mc/authentication/login_with_xbox", 200, "{\"access_token\":\"nuevo\",\"expires_in\":86400}");
        assertEquals("nuevo", accounts.session().accessToken());
    }

    @Test
    void canBeCancelledWhileWaiting() {
        server.answer("/device", 200, DEVICE.formatted(60, 900));
        assertThrows(InterruptedIOException.class, () -> accounts.signInWithCode(code -> Thread.currentThread().interrupt()));
        assertTrue(Thread.interrupted());
        assertTrue(accounts.playerName().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"/mc/entitlements/mcstore,200,'{\"items\":[{\"name\":\"product_minecraft_bedrock\"}]}',licencia",
            "/mc/minecraft/profile,404,'{}',nombre", "/xsts,401,'{\"XErr\":2148916238}',menor",
            "/mc/authentication/login_with_xbox,403,'{\"errorMessage\":\"Forbidden\"}',código 403: Forbidden",
            "/token,400,'{\"error\":\"authorization_declined\"}',cancelado", "/token,400,'{\"error\":\"expired_token\"}',caducado",
            "/token,400,'{\"error\":\"invalid_grant\",\"error_description\":\"No vale\\r\\nTrace ID: 1\"}',código 400: No vale)",
            "/device,400,'{\"error\":\"invalid_client\"}',invalid_client"})
    void rejectionsAreExplainedAndLeaveNoSession(String path, int status, String body, String expected) {
        server.answer(path, status, body);
        AuthException e = assertThrows(AuthException.class, () -> accounts.signInWithCode(code -> { }));
        assertTrue(e.getMessage().contains(expected), e.getMessage());
        assertTrue(accounts.playerName().isEmpty());
    }
}
