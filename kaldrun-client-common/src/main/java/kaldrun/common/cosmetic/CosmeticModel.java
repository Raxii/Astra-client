package kaldrun.common.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Geometría de un archivo GLB: triángulos con color por material. Admite sólo lo que generan nuestros modelos
 * (posiciones, normales e índices en un único búfer) y rechaza cualquier otra cosa. Nunca ejecuta nada.
 */
public final class CosmeticModel {

    public static final int MAX_TRIANGLES = 2000;
    private static final int MAGIC = 0x46546C67;
    private static final int JSON = 0x4E4F534A;
    private static final int BINARY = 0x004E4942;

    /** @param vertices por vértice: x, y, z, normal x, normal y, normal z; tres vértices por triángulo */
    public record Part(int red, int green, int blue, boolean glows, float[] vertices) {
    }

    private final List<Part> parts = new ArrayList<>();
    private int triangles;

    private CosmeticModel() {
    }

    public List<Part> parts() {
        return parts;
    }

    public int triangles() {
        return triangles;
    }

    /** @throws IllegalArgumentException si el archivo está dañado o usa algo no admitido */
    public static CosmeticModel parse(byte[] glb) {
        try {
            ByteBuffer in = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
            if (in.getInt() != MAGIC || in.getInt() != 2 || in.getInt() != glb.length) {
                throw new IllegalArgumentException("Cabecera incorrecta");
            }
            JsonObject json = JsonParser.parseString(new String(chunk(in, JSON), StandardCharsets.UTF_8)).getAsJsonObject();
            ByteBuffer data = ByteBuffer.wrap(chunk(in, BINARY)).order(ByteOrder.LITTLE_ENDIAN);
            CosmeticModel model = new CosmeticModel();
            for (JsonElement mesh : json.getAsJsonArray("meshes")) {
                for (JsonElement primitive : mesh.getAsJsonObject().getAsJsonArray("primitives")) {
                    model.add(json, data, primitive.getAsJsonObject());
                }
            }
            return model;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Modelo no válido", e);
        }
    }

    private static byte[] chunk(ByteBuffer in, int type) {
        int length = in.getInt();
        if (in.getInt() != type || length < 0 || length > in.remaining()) {
            throw new IllegalArgumentException("Bloque incorrecto");
        }
        byte[] bytes = new byte[length];
        in.get(bytes);
        return bytes;
    }

    private void add(JsonObject json, ByteBuffer data, JsonObject primitive) {
        JsonObject attributes = primitive.getAsJsonObject("attributes");
        float[] positions = vectors(json, data, attributes.get("POSITION").getAsInt());
        float[] normals = vectors(json, data, attributes.get("NORMAL").getAsInt());
        int[] indices = indices(json, data, primitive.get("indices").getAsInt());
        triangles += indices.length / 3;
        if (indices.length % 3 != 0 || triangles > MAX_TRIANGLES) {
            throw new IllegalArgumentException("Demasiados triángulos o índices incompletos");
        }
        float[] vertices = new float[indices.length * 6];
        for (int i = 0; i < indices.length; i++) {
            System.arraycopy(positions, indices[i] * 3, vertices, i * 6, 3);
            System.arraycopy(normals, indices[i] * 3, vertices, i * 6 + 3, 3);
        }
        JsonObject material = json.getAsJsonArray("materials").get(primitive.get("material").getAsInt()).getAsJsonObject();
        JsonArray base = material.getAsJsonObject("pbrMetallicRoughness").getAsJsonArray("baseColorFactor");
        float glow = 0;
        if (material.has("emissiveFactor")) {
            for (JsonElement e : material.getAsJsonArray("emissiveFactor")) {
                glow += e.getAsFloat();
            }
        }
        parts.add(new Part(channel(base, 0), channel(base, 1), channel(base, 2), glow > 0.5f, vertices));
    }

    /** glTF guarda los colores en espacio lineal y Minecraft los espera en sRGB. */
    private static int channel(JsonArray color, int index) {
        double c = Math.max(0, Math.min(1, color.get(index).getAsDouble()));
        return (int) Math.round(255 * (c <= 0.0031308 ? c * 12.92 : 1.055 * Math.pow(c, 1 / 2.4) - 0.055));
    }

    private static float[] vectors(JsonObject json, ByteBuffer data, int index) {
        JsonObject accessor = json.getAsJsonArray("accessors").get(index).getAsJsonObject();
        if (accessor.get("componentType").getAsInt() != 5126 || !accessor.get("type").getAsString().equals("VEC3")) {
            throw new IllegalArgumentException("Se esperaban vectores de tres decimales");
        }
        ByteBuffer view = view(json, data, accessor);
        float[] out = new float[count(accessor) * 3];
        view.asFloatBuffer().get(out);
        for (float f : out) {
            if (!(Math.abs(f) < 16)) { // también descarta NaN
                throw new IllegalArgumentException("Coordenada fuera de rango");
            }
        }
        return out;
    }

    private static int[] indices(JsonObject json, ByteBuffer data, int index) {
        JsonObject accessor = json.getAsJsonArray("accessors").get(index).getAsJsonObject();
        if (accessor.get("componentType").getAsInt() != 5123) {
            throw new IllegalArgumentException("Se esperaban índices de 16 bits");
        }
        ByteBuffer view = view(json, data, accessor);
        int[] out = new int[count(accessor)];
        for (int i = 0; i < out.length; i++) {
            out[i] = Short.toUnsignedInt(view.getShort());
        }
        return out;
    }

    private static int count(JsonObject accessor) {
        int count = accessor.get("count").getAsInt();
        if (count < 0 || count > MAX_TRIANGLES * 3) {
            throw new IllegalArgumentException("Cantidad no válida");
        }
        return count;
    }

    private static ByteBuffer view(JsonObject json, ByteBuffer data, JsonObject accessor) {
        JsonObject view = json.getAsJsonArray("bufferViews").get(accessor.get("bufferView").getAsInt()).getAsJsonObject();
        if (view.has("byteStride")) {
            throw new IllegalArgumentException("Búfer intercalado no admitido");
        }
        int offset = (view.has("byteOffset") ? view.get("byteOffset").getAsInt() : 0)
                + (accessor.has("byteOffset") ? accessor.get("byteOffset").getAsInt() : 0);
        return data.slice(offset, data.limit() - offset).order(ByteOrder.LITTLE_ENDIAN);
    }
}
