package kaldrun.launcher.performance;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Mods de optimización de un perfil.
 *
 * @param off      proyectos recomendados que el jugador ha quitado
 * @param extra    proyectos no recomendados que ha añadido
 * @param beta     si acepta versiones beta cuando no hay una estable
 * @param current  archivos en uso, o nulo antes de la primera instalación
 * @param previous los anteriores, para poder volver atrás
 * @param history  cambios, primero el más reciente
 */
public record PerformanceState(int format, boolean enabled, Set<String> off, Set<String> extra, boolean beta,
                               ModSet current, ModSet previous, List<Change> history) {

    public static final PerformanceState DEFAULT =
            new PerformanceState(1, true, Set.of(), Set.of(), false, null, null, List.of());
    private static final int MAX_HISTORY = 20;

    public record Change(String date, List<String> lines) {
    }

    /** Un archivo escrito por otra versión puede no tener todos los campos. */
    public PerformanceState {
        off = off == null ? Set.of() : Set.copyOf(off);
        extra = extra == null ? Set.of() : Set.copyOf(extra);
        history = history == null ? List.of() : List.copyOf(history);
    }

    public boolean uses(PerformanceMod mod) {
        return mod.recommended() ? !off.contains(mod.project()) : extra.contains(mod.project());
    }

    PerformanceState with(PerformanceMod mod, boolean use) {
        Set<String> changedOff = new LinkedHashSet<>(off);
        Set<String> changedExtra = new LinkedHashSet<>(extra);
        Set<String> target = mod.recommended() ? changedOff : changedExtra;
        if (use == mod.recommended()) {
            target.remove(mod.project());
        } else {
            target.add(mod.project());
        }
        return new PerformanceState(format, enabled, changedOff, changedExtra, beta, current, previous, history);
    }

    PerformanceState with(boolean nowEnabled, boolean nowBeta) {
        return new PerformanceState(format, nowEnabled, off, extra, nowBeta, current, previous, history);
    }

    PerformanceState with(ModSet next, List<String> changes) {
        List<Change> log = new ArrayList<>(history);
        if (!changes.isEmpty()) {
            log.addFirst(new Change(Instant.now().toString(), List.copyOf(changes)));
        }
        return new PerformanceState(format, enabled, off, extra, beta, next, current,
                log.subList(0, Math.min(log.size(), MAX_HISTORY)));
    }
}
