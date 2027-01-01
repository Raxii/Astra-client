package kaldrun.launcher.content;

import kaldrun.launcher.content.Modrinth.Dependency;
import kaldrun.launcher.content.Modrinth.Version;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResolverTest {

    private static Version version(String id, boolean stable, Dependency... dependencies) {
        return new Version(id, id.substring(0, 1), id, stable, "", id + ".jar", "", "", 1, List.of(), List.of(dependencies));
    }

    private static Resolver resolver(Set<String> provided, boolean beta, Map<String, List<Version>> all) {
        return new Resolver(p -> all.getOrDefault(p, List.of()), beta, provided);
    }

    private static List<String> ids(Resolver resolver) {
        return resolver.chosen().stream().map(Version::id).toList();
    }

    @Test
    void picksAnOlderVersionWhenTheNewestConflicts() throws IOException {
        // Como Iris, que sólo funciona con una versión exacta de Sodium.
        Resolver r = resolver(Set.of(), false, Map.of(
                "a", List.of(version("a2", true), version("a1", true)),
                "b", List.of(version("b2", true, new Dependency("a", "a1", "required")), version("b1", true, new Dependency("a", null, "required")))));
        assertTrue(r.add("a", null));
        assertTrue(r.add("b", null));
        assertEquals("a1", r.chosen().stream().filter(v -> v.project().equals("a")).findFirst().orElseThrow().id());
    }

    @Test
    void leavesNothingBehindWhenImpossible() throws IOException {
        Resolver r = resolver(Set.of(), false, Map.of(
                "a", List.of(version("a1", true)),
                "b", List.of(version("b1", true, new Dependency("c", null, "required"), new Dependency("a", null, "incompatible"))),
                "c", List.of(version("c1", true))));
        assertTrue(r.add("a", null));
        assertFalse(r.add("b", null));
        assertEquals(List.of("a1"), ids(r));
    }

    @Test
    void betaIsOptionalAndProvidedIsNotRepeated() throws IOException {
        Map<String, List<Version>> all = Map.of("a", List.of(version("a1", false)),
                "b", List.of(version("b1", true, new Dependency("p", null, "required"))));
        assertFalse(resolver(Set.of(), false, all).add("a", null));
        assertTrue(resolver(Set.of(), true, all).add("a", null));
        Resolver r = resolver(Set.of("p"), false, all);
        assertTrue(r.add("b", null));
        assertEquals(List.of("b1"), ids(r));
    }
}
