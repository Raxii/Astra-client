package kaldrun.launcher.data;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

/**
 * Borrado completo de la carpeta de datos. Es idempotente y nunca sale de {@link AppPaths#root()}:
 * los enlaces simbólicos y las uniones (junctions) se eliminan como enlaces, sin tocar su destino.
 */
public final class DataCleaner {

    /** Elemento que no se pudo eliminar y motivo comunicado por el sistema. */
    public record Failure(Path path, String reason) {
    }

    /** {@code complete} sólo es verdadero si se ha comprobado que la carpeta ya no existe. */
    public record Report(boolean complete, List<Failure> failures) {
    }

    private DataCleaner() {
    }

    /**
     * @throws IOException si la carpeta no se puede identificar como propia; en ese caso no se borra nada
     */
    public static Report clean(AppPaths paths) throws IOException {
        Path root = paths.root();
        if (Files.notExists(root, LinkOption.NOFOLLOW_LINKS)) {
            return new Report(true, List.of());
        }
        if (!isRealDirectory(attributes(root))) {
            throw new IOException("No se limpia " + root + ": no es una carpeta real");
        }
        if (!Files.isRegularFile(paths.marker(), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("No se limpia " + root + ": falta la marca de propiedad");
        }

        List<Failure> failures = new ArrayList<>();
        deleteChildren(root, paths.marker(), failures);
        // La marca se borra al final: si algo queda bloqueado, el reintento sigue autorizado.
        if (failures.isEmpty()) {
            delete(paths.marker(), failures);
            delete(root, failures);
        }
        return new Report(Files.notExists(root, LinkOption.NOFOLLOW_LINKS), List.copyOf(failures));
    }

    /**
     * Elimina una parte de la carpeta de datos, por ejemplo un perfil.
     *
     * @throws IllegalArgumentException si {@code target} no está dentro de la carpeta de datos
     */
    public static Report deleteInside(AppPaths paths, Path target) throws IOException {
        Path checked = AppPaths.inside(paths.root(), paths.root().relativize(target).toString());
        if (!Files.isRegularFile(paths.marker(), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("No se elimina " + checked + ": falta la marca de propiedad");
        }
        // Una junction intermedia llevaría el borrado fuera de la carpeta.
        for (Path p = checked.getParent(); !p.equals(paths.root().getParent()); p = p.getParent()) {
            if (Files.exists(p, LinkOption.NOFOLLOW_LINKS) && !isRealDirectory(attributes(p))) {
                throw new IOException("No se elimina " + checked + ": " + p + " es un enlace");
            }
        }
        List<Failure> failures = new ArrayList<>();
        deleteTree(checked, failures);
        return new Report(Files.notExists(checked, LinkOption.NOFOLLOW_LINKS), List.copyOf(failures));
    }

    private static void deleteChildren(Path directory, Path excluded, List<Failure> failures) {
        List<Path> children = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
            stream.forEach(children::add);
        } catch (IOException | DirectoryIteratorException e) {
            failures.add(new Failure(directory, describe(e)));
            return;
        }
        for (Path child : children) {
            if (!child.equals(excluded)) {
                deleteTree(child, failures);
            }
        }
    }

    private static void deleteTree(Path path, List<Failure> failures) {
        int before = failures.size();
        try {
            if (isRealDirectory(attributes(path))) {
                deleteChildren(path, null, failures);
            }
        } catch (NoSuchFileException e) {
            return;
        } catch (IOException e) {
            failures.add(new Failure(path, describe(e)));
            return;
        }
        // Si falló un descendiente, la carpeta no está vacía: se informa sólo de la causa real.
        if (failures.size() == before) {
            delete(path, failures);
        }
    }

    private static void delete(Path path, List<Failure> failures) {
        try {
            try {
                Files.deleteIfExists(path);
            } catch (AccessDeniedException e) {
                // Windows rechaza borrar elementos de sólo lectura.
                if (!attributes(path).isSymbolicLink()) {
                    Files.setAttribute(path, "dos:readonly", false, LinkOption.NOFOLLOW_LINKS);
                }
                Files.deleteIfExists(path);
            }
        } catch (IOException e) {
            failures.add(new Failure(path, describe(e)));
        }
    }

    private static BasicFileAttributes attributes(Path path) throws IOException {
        return Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }

    /** En Windows una junction se declara a la vez como directorio y como {@code isOther}. */
    private static boolean isRealDirectory(BasicFileAttributes attributes) {
        return attributes.isDirectory() && !attributes.isSymbolicLink() && !attributes.isOther();
    }

    private static String describe(Exception e) {
        return e.getClass().getSimpleName() + ": " + e.getMessage();
    }
}
