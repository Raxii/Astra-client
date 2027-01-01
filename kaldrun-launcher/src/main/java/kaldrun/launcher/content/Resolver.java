package kaldrun.launcher.content;

import kaldrun.launcher.content.Modrinth.Dependency;
import kaldrun.launcher.content.Modrinth.Version;

import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Elige una versión de cada mod, con sus dependencias obligatorias, que funcione junto a las demás. */
public final class Resolver {

    /** Versiones de un proyecto que sirven para el perfil, primero la más reciente. */
    public interface Source {
        List<Version> find(String project) throws IOException;
    }

    private final Source source;
    private final boolean beta;
    private final Set<String> provided;
    private final Map<String, Version> chosen = new LinkedHashMap<>();
    private final Map<String, List<Version>> known = new HashMap<>();

    /**
     * @param beta     si se admiten versiones beta y alfa cuando no hay una estable
     * @param provided proyectos que el perfil ya tiene y no hay que volver a instalar
     */
    public Resolver(Source source, boolean beta, Set<String> provided) {
        this.source = source;
        this.beta = beta;
        this.provided = provided;
    }

    public Collection<Version> chosen() {
        return Collections.unmodifiableCollection(chosen.values());
    }

    public boolean has(String project) {
        return chosen.containsKey(project);
    }

    /**
     * Añade un mod con lo que necesita.
     *
     * @param exact identificador de la única versión que sirve, o nulo
     * @return falso si no hay ninguna compatible; en ese caso no cambia nada
     */
    public boolean add(String project, String exact) throws IOException {
        Map<String, Version> before = new LinkedHashMap<>(chosen);
        if (tryAdd(project, exact)) {
            return true;
        }
        restore(before);
        return false;
    }

    private boolean tryAdd(String project, String exact) throws IOException {
        if (provided.contains(project)) {
            return true;
        }
        Version present = chosen.get(project);
        if (present != null && (exact == null || present.id().equals(exact))) {
            return true;
        }
        for (Version candidate : candidates(project, exact)) {
            Map<String, Version> before = new LinkedHashMap<>(chosen);
            chosen.put(project, candidate);
            if (compatible(candidate) && addRequired(candidate)) {
                return true;
            }
            restore(before);
        }
        return false;
    }

    private void restore(Map<String, Version> before) {
        chosen.clear();
        chosen.putAll(before);
    }

    /** Las más recientes primero. Basta con probar unas pocas: más atrás ya no reciben correcciones. */
    private List<Version> candidates(String project, String exact) throws IOException {
        if (!known.containsKey(project)) {
            known.put(project, source.find(project));
        }
        List<Version> all = known.get(project);
        if (exact != null) {
            return all.stream().filter(v -> v.id().equals(exact)).toList();
        }
        List<Version> stable = all.stream().filter(Version::stable).limit(5).toList();
        return stable.isEmpty() && beta ? all.stream().limit(5).toList() : stable;
    }

    private boolean addRequired(Version version) throws IOException {
        for (Dependency dependency : version.dependencies()) {
            if ("required".equals(dependency.type()) && dependency.project() != null
                    && !tryAdd(dependency.project(), dependency.version())) {
                return false;
            }
        }
        return true;
    }

    /** Respeta las incompatibilidades que declara cualquiera de los dos autores. */
    private boolean compatible(Version candidate) {
        return chosen.values().stream().allMatch(other -> !conflicts(candidate, other) && !conflicts(other, candidate));
    }

    private static boolean conflicts(Version a, Version b) {
        return a.dependencies().stream().anyMatch(d -> "incompatible".equals(d.type())
                && (d.version() != null ? d.version().equals(b.id()) : b.project().equals(d.project())));
    }
}
