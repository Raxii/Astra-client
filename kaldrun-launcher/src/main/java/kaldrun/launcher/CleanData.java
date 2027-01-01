package kaldrun.launcher;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.data.InstanceLock;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Borrado de datos que pide el desinstalador: {@code --clean-data <informe>}. El informe tiene una línea por archivo
 * que no se pudo eliminar y queda vacío si todo fue bien.
 */
final class CleanData {

    static final String OPTION = "--clean-data";
    static final int COMPLETE = 0;
    static final int INCOMPLETE = 3;

    private CleanData() {
    }

    static int run(AppPaths paths, Path report) throws IOException {
        List<String> problems = new ArrayList<>();
        if (Files.exists(paths.root())) {
            try {
                clean(paths, problems);
            } catch (IOException e) {
                problems.add(e.getMessage()); // por ejemplo, una carpeta con el mismo nombre que no es de AZKERON
            }
        }
        Files.write(report, problems, StandardCharsets.UTF_8);
        return problems.isEmpty() ? COMPLETE : INCOMPLETE;
    }

    private static void clean(AppPaths paths, List<String> problems) throws IOException {
        if (paths.isOwned()) {
            Optional<InstanceLock> lock = InstanceLock.acquire(paths);
            if (lock.isEmpty()) {
                problems.add("AZKERON está abierto. Ciérralo y vuelve a intentarlo.");
                return;
            }
            lock.get().close(); // el propio bloqueo es un archivo que hay que borrar
        }
        DataCleaner.clean(paths).failures().forEach(f -> problems.add(f.path().toString()));
    }
}
