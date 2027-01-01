package kaldrun.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.List;

/** Una opción entre varias. Cada una se traduce como {@code kaldrun.choice.<valor>}. */
public final class ChoiceSetting extends Setting<String> {

    public final List<String> choices;

    public ChoiceSetting(String id, String defaultValue, String... choices) {
        super(id, defaultValue);
        this.choices = List.of(choices);
    }

    public boolean is(String choice) {
        return get().equals(choice);
    }

    public void cycle(int step) {
        set(choices.get(Math.floorMod(choices.indexOf(get()) + step, choices.size())));
    }

    @Override
    String sanitize(String value) {
        return choices.contains(value) ? value : defaultValue();
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        set(json.getAsString());
    }
}
