package kaldrun.common.setting;

import com.google.gson.JsonElement;

/** Opción de un módulo. Su nombre visible es la traducción de {@code kaldrun.setting.<id>}. */
public abstract class Setting<T> {

    private final String id;
    private final T defaultValue;
    private T value;

    Setting(String id, T defaultValue) {
        this.id = id;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public final String id() {
        return id;
    }

    public final T get() {
        return value;
    }

    /** Los valores fuera de rango se ajustan al más cercano. */
    public final void set(T value) {
        this.value = sanitize(value);
    }

    public final void reset() {
        value = defaultValue;
    }

    public final T defaultValue() {
        return defaultValue;
    }

    T sanitize(T value) {
        return value;
    }

    public abstract JsonElement toJson();

    /** @throws RuntimeException si el JSON no tiene el tipo esperado */
    public abstract void fromJson(JsonElement json);
}
