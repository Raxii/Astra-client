package kaldrun.launcher.performance;

import java.util.List;
import java.util.Optional;

/**
 * Conjunto exacto de archivos elegido para una versión de Minecraft. Se guarda para que el juego abra siempre con los
 * mismos hasta que el jugador acepte una actualización.
 *
 * @param created fecha ISO 8601
 * @param missing nombres de mods recomendados que no existen para esta versión
 */
public record ModSet(int format, String minecraft, String created, List<Entry> entries, List<String> missing) {

    /**
     * @param project  proyecto de Modrinth
     * @param name     nombre visible
     * @param library  si sólo está porque otro lo necesita
     * @param requires proyectos que deben acompañarlo
     */
    public record Entry(String project, String name, String versionId, String version, boolean stable, String file,
                        String url, String sha512, long size, boolean library, List<String> requires) {

        /** Página oficial con los cambios de la versión. */
        public String page() {
            return "https://modrinth.com/mod/" + project + "/version/" + versionId;
        }
    }

    public Optional<Entry> find(String project) {
        return entries.stream().filter(e -> e.project().equals(project)).findFirst();
    }
}
