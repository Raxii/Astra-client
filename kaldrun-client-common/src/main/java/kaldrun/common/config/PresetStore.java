package kaldrun.common.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.common.module.ClientModule;
import kaldrun.common.module.ModuleRegistry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Configuraciones de módulos con nombre. Hay una activa; las otras permanecen en disco. Las cuatro iniciales se
 * pueden modificar y restaurar, pero no borrar.
 */
public final class PresetStore {

    private static final int FORMAT = 1;
    private static final int MAX_PRESETS = 50;
    private static final int MAX_NAME = 32;
    private static final int MAX_IMPORT = 64 * 1024;

    private static final Set<String> COMMON = Set.of("fps", "ping", "cps", "keystrokes", "armor", "effects", "toggle_sprint");
    /** Identificador de traducción y módulos activados. */
    private static final Map<String, Set<String>> BUILT_IN = Map.of(
            "general", with("coordinates", "direction"),
            "bedwars", with("resources", "game_timer"),
            "skywars", with("supplies", "player_status"),
            "practice", with("performance", "crosshair"));
    private static final List<String> ORDER = List.of("general", "bedwars", "skywars", "practice");

    private final Path directory;
    private final Path stateFile;
    private final ModuleRegistry modules;
    private final List<String> names = new ArrayList<>(ORDER);
    private String active;

    public PresetStore(Path directory, ModuleRegistry modules) throws IOException {
        this.directory = directory.resolve("presets");
        this.stateFile = directory.resolve("client.json");
        this.modules = modules;
        if (Files.isDirectory(this.directory)) {
            try (Stream<Path> files = Files.list(this.directory)) {
                files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".json"))
                        .map(f -> f.substring(0, f.length() - 5)).filter(PresetStore::isValidName)
                        .filter(n -> !ORDER.contains(n)).sorted(String.CASE_INSENSITIVE_ORDER).limit(MAX_PRESETS)
                        .forEach(names::add);
            }
        }
        JsonObject state = ConfigFile.read(stateFile);
        String saved = state.has("preset") && state.get("preset").isJsonPrimitive() ? state.get("preset").getAsString() : "";
        load(names.contains(saved) ? saved : ORDER.get(0));
    }

    private static Set<String> with(String... extra) {
        return Stream.concat(COMMON.stream(), Stream.of(extra)).collect(Collectors.toUnmodifiableSet());
    }

    public List<String> names() {
        return Collections.unmodifiableList(names);
    }

    public String active() {
        return active;
    }

    public static boolean isBuiltIn(String name) {
        return ORDER.contains(name);
    }

    /** El nombre también es el del archivo: letras, cifras, espacios, guion y guion bajo. */
    public static boolean isValidName(String name) {
        return name.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} _-]{0," + (MAX_NAME - 1) + "}") && name.equals(name.strip())
                && !name.matches("(?i)(con|prn|aux|nul|com\\d|lpt\\d)");
    }

    public void save() throws IOException {
        ConfigFile.write(file(active), export());
        JsonObject state = new JsonObject();
        state.addProperty("format", FORMAT);
        state.addProperty("preset", active);
        ConfigFile.write(stateFile, state);
    }

    /** Guarda la activa y cambia a otra. */
    public void select(String name) throws IOException {
        if (!names.contains(name)) {
            throw new IllegalArgumentException("Configuración desconocida: " + name);
        }
        save();
        load(name);
        save();
    }

    /** Copia la activa con otro nombre y pasa a usar la copia. */
    public void create(String name) throws IOException {
        if (!isValidName(name) || names.stream().anyMatch(name::equalsIgnoreCase) || names.size() >= MAX_PRESETS) {
            throw new IllegalArgumentException("Nombre no válido o repetido: " + name);
        }
        save();
        names.add(name);
        active = name;
        save();
    }

    public void delete(String name) throws IOException {
        if (isBuiltIn(name) || !names.contains(name)) {
            throw new IllegalArgumentException("No se puede borrar: " + name);
        }
        if (name.equals(active)) {
            load(ORDER.get(0));
        }
        names.remove(name);
        Files.deleteIfExists(file(name));
        save();
    }

    /** Valores iniciales de la configuración activa. */
    public void restore() {
        Set<String> enabled = BUILT_IN.getOrDefault(active, COMMON);
        for (ClientModule module : modules.all()) {
            module.reset();
            module.setEnabled(enabled.contains(module.id()));
        }
    }

    public String exportText() {
        return ConfigFile.text(export());
    }

    /**
     * Sustituye la configuración activa.
     *
     * @throws IllegalArgumentException si el texto no es una configuración; en ese caso no cambia nada
     */
    public void importText(String text) {
        JsonObject json;
        try {
            if (text.length() > MAX_IMPORT) {
                throw new IllegalArgumentException("Demasiado largo");
            }
            json = JsonParser.parseString(text).getAsJsonObject();
            if (json.get("format").getAsInt() != FORMAT) {
                throw new IllegalArgumentException("Formato desconocido");
            }
            json.getAsJsonObject("modules").size();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("El texto no es una configuración válida", e);
        }
        apply(json);
    }

    private JsonObject export() {
        JsonObject values = new JsonObject();
        modules.all().forEach(m -> values.add(m.id(), m.toJson()));
        JsonObject json = new JsonObject();
        json.addProperty("format", FORMAT);
        json.add("modules", values);
        return json;
    }

    private void load(String name) throws IOException {
        active = name;
        apply(ConfigFile.read(file(name)));
    }

    /** Los módulos que no aparezcan, por ser de una versión posterior, quedan con sus valores iniciales. */
    private void apply(JsonObject json) {
        restore();
        if (json.get("modules") instanceof JsonObject values) {
            for (ClientModule module : modules.all()) {
                if (values.get(module.id()) instanceof JsonObject value) {
                    module.fromJson(value);
                }
            }
        }
    }

    private Path file(String name) {
        return directory.resolve(name + ".json");
    }
}
