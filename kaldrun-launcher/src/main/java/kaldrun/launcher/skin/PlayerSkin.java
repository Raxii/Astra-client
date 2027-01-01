package kaldrun.launcher.skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.launcher.net.Downloader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

/** Skin que un jugador lleva puesta en Minecraft. Mojang la publica para todos: no hace falta la sesión. */
public record PlayerSkin(SkinImage image, boolean slim) {

    /** Dónde está la imagen. */
    record Source(String url, boolean slim) {
    }

    private static final String PROFILE = "https://sessionserver.mojang.com/session/minecraft/profile/";
    private static final Pattern TEXTURE = Pattern.compile("https?://textures\\.minecraft\\.net/texture/([0-9a-f]{1,64})");
    private static final int MAX_BYTES = 1024 * 1024;

    /** Nulo si el jugador usa una de las skins predeterminadas del juego. */
    public static PlayerSkin fetch(Downloader downloader, String playerId) throws IOException {
        Source source = source(downloader.text(PROFILE + playerId));
        return source == null ? null : new PlayerSkin(SkinImage.read(downloader.bytes(source.url(), MAX_BYTES)), source.slim());
    }

    static Source source(String profile) throws IOException {
        try {
            for (JsonElement property : JsonParser.parseString(profile).getAsJsonObject().getAsJsonArray("properties")) {
                if (!property.getAsJsonObject().get("name").getAsString().equals("textures")) {
                    continue;
                }
                String value = new String(Base64.getDecoder().decode(property.getAsJsonObject().get("value").getAsString()), StandardCharsets.UTF_8);
                JsonObject skin = JsonParser.parseString(value).getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN");
                if (skin == null) {
                    return null;
                }
                var address = TEXTURE.matcher(skin.get("url").getAsString()); // llega con http; se pide siempre con https
                if (!address.matches()) {
                    throw new IOException("Dirección de skin inesperada");
                }
                JsonObject metadata = skin.getAsJsonObject("metadata");
                return new Source("https://textures.minecraft.net/texture/" + address.group(1),
                        metadata != null && metadata.has("model") && metadata.get("model").getAsString().equals("slim"));
            }
            return null;
        } catch (RuntimeException e) {
            throw new IOException("Respuesta inesperada de Minecraft", e);
        }
    }
}
