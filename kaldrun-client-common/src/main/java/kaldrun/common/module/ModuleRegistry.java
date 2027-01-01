package kaldrun.common.module;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Módulos disponibles, en orden de registro y sin identificadores repetidos. */
public final class ModuleRegistry {

    private final Map<String, ClientModule> modules = new LinkedHashMap<>();

    public void register(ClientModule module) {
        if (modules.putIfAbsent(module.id(), module) != null) {
            throw new IllegalArgumentException("Módulo ya registrado: " + module.id());
        }
    }

    public Optional<ClientModule> find(String id) {
        return Optional.ofNullable(modules.get(id));
    }

    public Collection<ClientModule> all() {
        return Collections.unmodifiableCollection(modules.values());
    }
}
