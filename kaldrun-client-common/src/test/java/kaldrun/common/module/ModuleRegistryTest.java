package kaldrun.common.module;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleRegistryTest {

    private static final class TestModule extends ClientModule {
        TestModule(String id) {
            super(id, Category.HUD);
        }
    }

    @Test
    void keepsRegistrationOrderAndFindsById() {
        ModuleRegistry registry = new ModuleRegistry();
        ClientModule b = new TestModule("b");
        ClientModule a = new TestModule("a");
        registry.register(b);
        registry.register(a);
        assertEquals(List.of(b, a), List.copyOf(registry.all()));
        assertSame(a, registry.find("a").orElseThrow());
        assertTrue(registry.find("c").isEmpty());
    }

    @Test
    void rejectsDuplicatesAndInvalidIds() {
        ModuleRegistry registry = new ModuleRegistry();
        registry.register(new TestModule("fps"));
        assertThrows(IllegalArgumentException.class, () -> registry.register(new TestModule("fps")));
        assertThrows(IllegalArgumentException.class, () -> new TestModule("../fps"));
    }
}
