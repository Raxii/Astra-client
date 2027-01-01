package kaldrun.common.emote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Animación por fotogramas clave. Los ángulos se guardan en grados y se entregan en radianes, con el convenio de
 * Minecraft: girar un brazo -90 en x lo extiende hacia delante.
 */
public final class Emote {

    public enum Bone { HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG }

    public enum Category { GREETING, CELEBRATION, DANCE, REACTION }

    /** Tiempo y tres valores. */
    private record Frame(float time, float x, float y, float z) {
    }

    private static final float FADE = 0.18f;
    public static final List<Emote> ALL = load();

    private final String id;
    private final Category category;
    private final float length;
    private final boolean loop;
    private final Map<Bone, List<Frame>> bones = new EnumMap<>(Bone.class);
    /** x: altura en bloques; y: giro en grados; z: sin uso. */
    private final List<Frame> root;

    private Emote(JsonObject json) {
        id = json.get("id").getAsString();
        category = Category.valueOf(json.get("category").getAsString().toUpperCase(Locale.ROOT));
        length = json.get("length").getAsFloat();
        loop = json.get("loop").getAsBoolean();
        JsonObject tracks = json.getAsJsonObject("bones");
        for (Map.Entry<String, JsonElement> track : tracks.entrySet()) {
            bones.put(Bone.valueOf(track.getKey().toUpperCase(Locale.ROOT)), frames(track.getValue().getAsJsonArray()));
        }
        root = json.has("root") ? frames(json.getAsJsonArray("root")) : List.of();
    }

    private static List<Emote> load() {
        try (InputStream in = Emote.class.getResourceAsStream("/kaldrun/emotes.json")) {
            List<Emote> emotes = new ArrayList<>();
            JsonArray json = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonArray();
            json.forEach(e -> emotes.add(new Emote(e.getAsJsonObject())));
            return List.copyOf(emotes);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<Frame> frames(JsonArray json) {
        List<Frame> frames = new ArrayList<>();
        for (JsonElement element : json) {
            JsonArray f = element.getAsJsonArray();
            Frame frame = new Frame(f.get(0).getAsFloat(), f.get(1).getAsFloat(), f.get(2).getAsFloat(), f.get(3).getAsFloat());
            if (frame.time < 0 || frame.time > length || !frames.isEmpty() && frame.time <= frames.get(frames.size() - 1).time) {
                throw new IllegalArgumentException(id + ": fotogramas desordenados o fuera de la duración");
            }
            frames.add(frame);
        }
        return frames;
    }

    public String id() {
        return id;
    }

    public Category category() {
        return category;
    }

    public boolean isFinished(float seconds) {
        return !loop && seconds >= length;
    }

    /** Cuánto pesa la animación frente a la postura normal: entra y sale con suavidad. */
    public float weight(float seconds) {
        float in = Math.min(1, seconds / FADE);
        return loop ? in : Math.min(in, Math.max(0, (length - seconds) / FADE));
    }

    /** @return ángulos en radianes, o nulo si no mueve esa parte */
    public float[] rotation(Bone bone, float seconds) {
        List<Frame> track = bones.get(bone);
        if (track == null) {
            return null;
        }
        float[] value = sample(track, seconds);
        for (int i = 0; i < 3; i++) {
            value[i] = (float) Math.toRadians(value[i]);
        }
        return value;
    }

    /** @return altura en bloques y giro en radianes del cuerpo entero */
    public float[] root(float seconds) {
        if (root.isEmpty()) {
            return new float[2];
        }
        float[] value = sample(root, seconds);
        return new float[] {value[0], (float) Math.toRadians(value[1])};
    }

    private float[] sample(List<Frame> track, float seconds) {
        float t = loop ? seconds % length : Math.min(seconds, length);
        Frame before = track.get(0);
        for (Frame after : track) {
            if (after.time >= t) {
                float span = after.time - before.time;
                float p = span <= 0 ? 1 : Math.max(0, (t - before.time) / span);
                p = p * p * (3 - 2 * p);
                return new float[] {before.x + (after.x - before.x) * p, before.y + (after.y - before.y) * p,
                        before.z + (after.z - before.z) * p};
            }
            before = after;
        }
        return new float[] {before.x, before.y, before.z};
    }
}
