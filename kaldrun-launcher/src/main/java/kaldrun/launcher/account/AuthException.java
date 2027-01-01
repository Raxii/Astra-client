package kaldrun.launcher.account;

/** Rechazo de la autenticación, con un mensaje apto para el usuario. Un fallo de red es IOException. */
public final class AuthException extends Exception {

    private static final long serialVersionUID = 1L;

    private final boolean signInAgain;

    public AuthException(String message) {
        this(message, false);
    }

    /** @param signInAgain la cuenta recordada ya no vale y hay que volver a conectarla */
    AuthException(String message, boolean signInAgain) {
        super(message);
        this.signInAgain = signInAgain;
    }

    boolean signInAgain() {
        return signInAgain;
    }
}
