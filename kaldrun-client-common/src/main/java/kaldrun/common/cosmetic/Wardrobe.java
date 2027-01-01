package kaldrun.common.cosmetic;

import com.google.gson.JsonObject;
import kaldrun.common.config.ConfigFile;
import kaldrun.common.cosmetic.Cosmetic.Slot;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lo que lleva puesto el jugador. El launcher escribe el mismo archivo desde su pantalla Cosméticos. */
public final class Wardrobe {

    /** Partículas de Minecraft que se dejan al caminar. */
    public static final List<String> TRAILS = List.of("none", "stars", "amethyst", "snow", "notes");

    private final Path file;
    private final Map<Slot, Cosmetic> worn = new EnumMap<>(Slot.class);
    private String trail = TRAILS.get(0);

    public Wardrobe(Path file) throws IOException {
        this.file = file;
        JsonObject json = ConfigFile.read(file);
        for (Slot slot : Slot.values()) {
            String id = text(json, key(slot));
            Cosmetic.ALL.stream().filter(c -> c.slot() == slot && c.id().equals(id)).findFirst()
                    .ifPresent(c -> worn.put(slot, c));
        }
        if (TRAILS.contains(text(json, "trail"))) {
            trail = text(json, "trail");
        }
    }

    private static String text(JsonObject json, String key) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : "";
    }

    private static String key(Slot slot) {
        return slot.name().toLowerCase(Locale.ROOT);
    }

    public Collection<Cosmetic> worn() {
        return Collections.unmodifiableCollection(worn.values());
    }

    public boolean wears(Cosmetic cosmetic) {
        return worn.get(cosmetic.slot()) == cosmetic;
    }

    /** Lo pone en su hueco, o lo quita si ya estaba. */
    public void toggle(Cosmetic cosmetic) {
        if (wears(cosmetic)) {
            worn.remove(cosmetic.slot());
        } else {
            worn.put(cosmetic.slot(), cosmetic);
        }
    }

    public String trail() {
        return trail;
    }

    public void setTrail(String trail) {
        if (!TRAILS.contains(trail)) {
            throw new IllegalArgumentException("Estela desconocida: " + trail);
        }
        this.trail = trail;
    }

    public void save() throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("format", 1);
        worn.forEach((slot, cosmetic) -> json.addProperty(key(slot), cosmetic.id()));
        json.addProperty("trail", trail);
        ConfigFile.write(file, json);
    }
}
