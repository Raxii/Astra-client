package kaldrun.common.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import kaldrun.common.setting.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Función del cliente que el jugador puede activar, desactivar y configurar. No contiene código de Minecraft:
 * cada versión del juego aporta el suyo desde su propio módulo Gradle.
 */
public abstract class ClientModule {

    public enum Category { HUD, BEDWARS, SKYWARS, PRACTICE }

    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]*");

    private final String id;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();
    private boolean enabled;

    /** @param id identificador estable; es la clave de la configuración guardada y de las traducciones */
    protected ClientModule(String id, Category category) {
        if (!ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Identificador de módulo no válido: " + id);
        }
        this.id = id;
        this.category = category;
    }

    protected final <S extends Setting<?>> S add(S setting) {
        if (settings.stream().anyMatch(s -> s.id().equals(setting.id()))) {
            throw new IllegalArgumentException("Opción repetida en " + id + ": " + setting.id());
        }
        settings.add(setting);
        return setting;
    }

    public final String id() {
        return id;
    }

    public final Category category() {
        return category;
    }

    public final List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    public final boolean isEnabled() {
        return enabled;
    }

    public final void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** Devuelve las opciones a sus valores iniciales. No cambia si está activado. */
    public void reset() {
        settings.forEach(Setting::reset);
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("enabled", enabled);
        JsonObject values = new JsonObject();
        settings.forEach(s -> values.add(s.id(), s.toJson()));
        json.add("settings", values);
        return json;
    }

    /** Lo que falte o no sea válido conserva el valor inicial: un archivo dañado nunca impide jugar. */
    public void fromJson(JsonObject json) {
        reset();
        enabled = json.has("enabled") && json.get("enabled").isJsonPrimitive() && json.get("enabled").getAsBoolean();
        if (json.get("settings") instanceof JsonObject values) {
            for (Setting<?> setting : settings) {
                JsonElement value = values.get(setting.id());
                if (value != null) {
                    try {
                        setting.fromJson(value);
                    } catch (RuntimeException e) {
                        setting.reset();
                    }
                }
            }
        }
    }
}
