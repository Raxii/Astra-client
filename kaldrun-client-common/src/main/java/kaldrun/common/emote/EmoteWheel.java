package kaldrun.common.emote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import kaldrun.common.config.ConfigFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Emotes favoritos del menú radial y el que se está reproduciendo. */
public final class EmoteWheel {

    public static final int SLOTS = 8;

    private final Path file;
    private final List<Emote> favourites = new ArrayList<>();
    private Emote playing;
    private long started;

    public EmoteWheel(Path file) throws IOException {
        this.file = file;
        JsonObject json = ConfigFile.read(file);
        if (json.get("favourites") instanceof JsonArray ids) {
            for (JsonElement id : ids) {
                Emote.ALL.stream().filter(e -> id.isJsonPrimitive() && e.id().equals(id.getAsString()))
                        .filter(e -> !favourites.contains(e) && favourites.size() < SLOTS).findFirst()
                        .ifPresent(favourites::add);
            }
        } else {
            favourites.addAll(Emote.ALL.subList(0, SLOTS));
        }
    }

    public List<Emote> favourites() {
        return favourites;
    }

    /** @return falso si no quedan huecos */
    public boolean toggle(Emote emote) {
        return favourites.remove(emote) || favourites.size() < SLOTS && favourites.add(emote);
    }

    public void save() throws IOException {
        JsonArray ids = new JsonArray();
        favourites.forEach(e -> ids.add(e.id()));
        JsonObject json = new JsonObject();
        json.addProperty("format", 1);
        json.add("favourites", ids);
        ConfigFile.write(file, json);
    }

    public void play(Emote emote, long now) {
        playing = emote;
        started = now;
    }

    public void stop() {
        playing = null;
    }

    /** Nulo si no hay ninguno. Se detiene solo al terminar. */
    public Emote playing(long now) {
        if (playing != null && playing.isFinished(seconds(now))) {
            playing = null;
        }
        return playing;
    }

    public float seconds(long now) {
        return (now - started) / 1e9f;
    }

    /** Hueco que señala el ratón, o -1 cerca del centro. El primero está arriba y siguen en sentido horario. */
    public static int slotAt(double dx, double dy, double innerRadius, int count) {
        if (count == 0 || Math.hypot(dx, dy) < innerRadius) {
            return -1;
        }
        double angle = Math.atan2(dx, -dy) / (2 * Math.PI);
        return Math.floorMod((int) Math.round(angle * count), count);
    }
}
