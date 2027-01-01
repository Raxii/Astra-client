package kaldrun.launcher.account;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.jna.platform.win32.Crypt32Util;
import kaldrun.launcher.data.JsonFiles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

/**
 * La cuenta recordada. Windows la cifra (DPAPI) para el usuario actual: el archivo no sirve en otro equipo ni con otro usuario.
 * La contraseña no está, porque AZKERON nunca la recibe.
 */
final class AccountStore {

    /** @param refreshToken permite pedir una sesión nueva sin volver a entrar; nulo si Microsoft no lo dio */
    record Saved(String playerId, String playerName, String refreshToken) {

        @Override
        public String toString() {
            return "Saved[" + playerName + "]"; // nunca el token
        }
    }

    private final Path file;

    AccountStore(Path file) {
        this.file = file;
    }

    /** Nulo si no hay cuenta o no se puede descifrar, por ejemplo si la carpeta viene de otro equipo. */
    Saved load() {
        if (!Files.exists(file)) {
            return null;
        }
        try {
            JsonObject json = JsonParser.parseString(new String(Crypt32Util.cryptUnprotectData(Files.readAllBytes(file)),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            return new Saved(json.get("id").getAsString(), json.get("name").getAsString(), json.get("refresh").getAsString());
        } catch (IOException | RuntimeException e) {
            Logger.getLogger("kaldrun").warning("No se pudo leer la cuenta recordada (" + e.getClass().getSimpleName() + ")");
            return null;
        }
    }

    void save(Saved account) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("id", account.playerId());
        json.addProperty("name", account.playerName());
        json.addProperty("refresh", account.refreshToken());
        try {
            JsonFiles.writeAtomically(file, Crypt32Util.cryptProtectData(json.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (RuntimeException e) { // Win32Exception
            throw new IOException("Windows no pudo cifrar la cuenta", e);
        }
    }

    void clear() throws IOException {
        Files.deleteIfExists(file);
    }
}
