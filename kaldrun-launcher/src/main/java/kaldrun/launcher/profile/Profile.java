package kaldrun.launcher.profile;

import kaldrun.launcher.game.GameVersion;

/**
 * Perfil de juego, con su propia carpeta de mundos, mods y opciones. Su versión no cambia: abrir un mundo
 * con una versión anterior puede dañarlo.
 *
 * @param resolution {@code ancho x alto} de la ventana, por ejemplo {@code 1600x900}; nulo si decide Minecraft
 * @param minMemoryMb memoria reservada al abrir, o 0 si decide Java
 */
public record Profile(String id, String name, String minecraftVersion, int memoryMb, String resolution,
                      int minMemoryMb) {

    public static final int MIN_MEMORY_MB = 1024;
    private static final int MAX_NAME = 40;

    public Profile {
        if (id == null || !id.matches("[a-z0-9]{1,32}")) {
            throw new IllegalArgumentException("Identificador de perfil no válido");
        }
        name = name == null ? "" : name.strip();
        if (name.isEmpty() || name.length() > MAX_NAME) {
            throw new IllegalArgumentException("El nombre debe tener entre 1 y " + MAX_NAME + " caracteres");
        }
        GameVersion.requireValidId(minecraftVersion);
        if (memoryMb < MIN_MEMORY_MB) {
            throw new IllegalArgumentException("La memoria mínima es " + MIN_MEMORY_MB + " MB");
        }
        if (minMemoryMb < 0 || minMemoryMb > memoryMb) {
            throw new IllegalArgumentException("La memoria mínima no puede superar a la máxima");
        }
        if (resolution != null && !resolution.matches("[1-9][0-9]{2,4}x[1-9][0-9]{2,4}")) {
            throw new IllegalArgumentException("Resolución no válida: " + resolution);
        }
    }

    public Profile(String id, String name, String minecraftVersion, int memoryMb) {
        this(id, name, minecraftVersion, memoryMb, null, 0);
    }

    public Profile withMemory(int min, int max) {
        return new Profile(id, name, minecraftVersion, max, resolution, min);
    }

    public Profile with(String newName, String newResolution) {
        return new Profile(id, newName, minecraftVersion, memoryMb, newResolution, minMemoryMb);
    }

    @Override
    public String toString() {
        return name;
    }
}
