package kaldrun.common.cosmetic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Cosmético incluido en el cliente. Su nombre visible es la traducción de {@code kaldrun.cosmetic.<id>}. */
public final class Cosmetic {

    /** Uno por hueco: se pueden combinar. */
    public enum Slot { HEAD, BACK, COMPANION }

    public static final List<Cosmetic> ALL = List.of(
            new Cosmetic("orbital_halo", Slot.HEAD),
            new Cosmetic("constellation_crown", Slot.HEAD),
            new Cosmetic("star_antennae", Slot.HEAD),
            new Cosmetic("crystal_wings", Slot.BACK),
            new Cosmetic("comet_thruster", Slot.BACK),
            new Cosmetic("ringed_companion", Slot.COMPANION));

    private final String id;
    private final Slot slot;
    private CosmeticModel model;

    private Cosmetic(String id, Slot slot) {
        this.id = id;
        this.slot = slot;
    }

    public String id() {
        return id;
    }

    public Slot slot() {
        return slot;
    }

    /** Se lee la primera vez que se usa. */
    public synchronized CosmeticModel model() {
        if (model == null) {
            try {
                model = CosmeticModel.parse(resource("model.glb"));
            } catch (IOException e) {
                throw new IllegalStateException("Falta el modelo " + id, e);
            }
        }
        return model;
    }

    public JsonObject metadata() throws IOException {
        return JsonParser.parseString(new String(resource("cosmetic.json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private byte[] resource(String file) throws IOException {
        try (InputStream in = Cosmetic.class.getResourceAsStream("/kaldrun/cosmetics/" + id + "/" + file)) {
            if (in == null) {
                throw new IOException("No existe " + id + "/" + file);
            }
            return in.readAllBytes();
        }
    }
}
