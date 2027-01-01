package kaldrun.launcher.content;

/** Tipos de contenido que se pueden instalar en un perfil. */
public enum ContentType {

    MOD("mod", "mods", ".jar", "fabric"),
    RESOURCE_PACK("resourcepack", "resourcepacks", ".zip", "minecraft"),
    SHADER("shader", "shaderpacks", ".zip", "iris"),
    /** Crea su propio perfil, por eso no tiene carpeta. */
    MODPACK("modpack", null, ".mrpack", "fabric");

    /** Nombre en la API de Modrinth. */
    final String id;
    /** Carpeta dentro del perfil. */
    public final String folder;
    public final String extension;
    final String loader;

    ContentType(String id, String folder, String extension, String loader) {
        this.id = id;
        this.folder = folder;
        this.extension = extension;
        this.loader = loader;
    }

    static ContentType of(String id) {
        for (ContentType type : values()) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Tipo de contenido desconocido: " + id);
    }
}
