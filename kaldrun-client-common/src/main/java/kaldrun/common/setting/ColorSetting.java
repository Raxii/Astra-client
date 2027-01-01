package kaldrun.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Color ARGB, guardado como {@code #AARRGGBB}. */
public final class ColorSetting extends Setting<Integer> {

    public ColorSetting(String id, int defaultValue) {
        super(id, defaultValue);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(String.format("#%08X", get()));
    }

    @Override
    public void fromJson(JsonElement json) {
        String text = json.getAsString();
        if (!text.matches("#[0-9A-Fa-f]{8}")) {
            throw new IllegalArgumentException("Color no válido: " + text);
        }
        set((int) Long.parseLong(text.substring(1), 16));
    }
}
