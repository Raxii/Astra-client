package kaldrun.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class IntSetting extends Setting<Integer> {

    public final int min;
    public final int max;
    /** Se muestra detrás del número, por ejemplo {@code %}. */
    public final String unit;

    public IntSetting(String id, int defaultValue, int min, int max, String unit) {
        super(id, defaultValue);
        this.min = min;
        this.max = max;
        this.unit = unit;
    }

    @Override
    Integer sanitize(Integer value) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        set(json.getAsInt());
    }
}
