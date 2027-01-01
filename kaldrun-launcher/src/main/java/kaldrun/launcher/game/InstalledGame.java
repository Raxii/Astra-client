package kaldrun.launcher.game;

import java.nio.file.Path;
import java.util.List;

/**
 * Todo lo necesario para iniciar una versión ya instalada.
 *
 * @param nativeJars      JAR con DLL que hay que extraer; vacío desde Minecraft 1.19
 * @param assetsDirectory carpeta de recursos con sus nombres originales, o nulo si usa el almacén moderno
 * @param resourcesInGame si esos recursos deben copiarse a la carpeta del perfil (anteriores a 1.6)
 * @param logging         argumento con la configuración de registro de Mojang, o nulo si no existe
 */
public record InstalledGame(GameVersion version, Path java, String mainClass, List<Path> classpath,
                            List<Path> managedMods, List<Path> nativeJars, List<String> jvmArguments,
                            List<String> gameArguments, String assetIndex, Path assetsDirectory,
                            boolean resourcesInGame, String logging) {

    /** Los mismos archivos con más mods administrados por el launcher. */
    public InstalledGame withMods(List<Path> extra) {
        List<Path> mods = new java.util.ArrayList<>(managedMods);
        mods.addAll(extra);
        return new InstalledGame(version, java, mainClass, classpath, List.copyOf(mods), nativeJars, jvmArguments,
                gameArguments, assetIndex, assetsDirectory, resourcesInGame, logging);
    }
}
