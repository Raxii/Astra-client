package kaldrun.launcher.account;

import kaldrun.launcher.game.Session;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * La cuenta conectada: una sola, recordada entre una vez y otra hasta cerrar la sesión. Al abrir AZKERON no se conecta a nada; la
 * sesión se renueva, y la licencia se vuelve a comprobar, cuando hace falta para jugar.
 */
public final class Accounts {

    private static final Logger LOG = Logger.getLogger("kaldrun");

    private final MicrosoftAuth auth;
    private final AccountStore store;
    private volatile AccountStore.Saved saved;
    private volatile MicrosoftAuth.Login login;

    public Accounts(HttpClient http, Path file) {
        this(http, AuthEndpoints.OFFICIAL, file);
    }

    Accounts(HttpClient http, AuthEndpoints endpoints, Path file) {
        auth = new MicrosoftAuth(http, endpoints);
        store = new AccountStore(file);
        saved = store.load();
    }

    /** Nombre del jugador de la cuenta conectada. */
    public Optional<String> playerName() {
        return Optional.ofNullable(saved).map(AccountStore.Saved::playerName);
    }

    /** Identificador público del jugador de la cuenta conectada. */
    public Optional<String> playerId() {
        return Optional.ofNullable(saved).map(AccountStore.Saved::playerId);
    }

    /** Sesión con licencia comprobada; si caducó, la renueva. Debe llamarse fuera del hilo de interfaz. */
    public Session session() throws IOException, AuthException {
        MicrosoftAuth.Login current = login;
        if (current != null && Instant.now().isBefore(current.expires())) {
            return current.session();
        }
        AccountStore.Saved account = saved;
        if (account == null) {
            throw new AuthException("Conecta tu cuenta para jugar.");
        }
        try {
            if (account.refreshToken() == null) {
                throw MicrosoftAuth.signInAgain();
            }
            accept(auth.renew(account.refreshToken()));
        } catch (AuthException e) {
            if (e.signInAgain()) {
                signOut();
            }
            throw e;
        }
        return login.session();
    }

    /**
     * Como {@link #session()}, pero si no hay red deja jugar sin conexión a la cuenta recordada, que sólo existe si antes se
     * comprobó su licencia. Un rechazo de Microsoft o de Minecraft no es un fallo de red: entonces no se juega.
     */
    public Session sessionToPlay() throws IOException, AuthException {
        try {
            return session();
        } catch (InterruptedIOException e) {
            throw e; // cancelado
        } catch (IOException e) {
            AccountStore.Saved account = saved;
            if (account == null) {
                throw e;
            }
            LOG.info("Se juega sin conexión: " + e.getMessage());
            return Session.offline(account.playerId(), account.playerName());
        }
    }

    /** Entra con una ventana del launcher. Debe llamarse fuera del hilo de interfaz. */
    public void signIn(SignInWindow window) throws IOException, AuthException {
        accept(auth.signIn(window));
    }

    /** Entrega un código y espera a que el jugador entre en el navegador. Debe llamarse fuera del hilo de interfaz. */
    public void signInWithCode(Consumer<SignInCode> show) throws IOException, AuthException {
        accept(auth.signInWithCode(show));
    }

    private void accept(MicrosoftAuth.Login accepted) {
        login = accepted;
        saved = new AccountStore.Saved(accepted.session().playerId(), accepted.session().playerName(), accepted.refreshToken());
        if (accepted.refreshToken() == null) {
            LOG.warning("Microsoft no ha dado permiso para recordar la cuenta");
            return;
        }
        try {
            store.save(saved);
        } catch (IOException e) { // se puede jugar igual; sólo no se recordará
            LOG.warning("No se pudo guardar la cuenta: " + e.getMessage());
        }
    }

    /** Olvida la cuenta, también en el disco. */
    public void signOut() throws IOException {
        login = null;
        saved = null;
        store.clear();
    }
}
