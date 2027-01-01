package kaldrun.launcher.skin;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.data.JsonFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Diseños guardados en este equipo, con sus versiones anteriores. No se envían a ningún sitio. */
public final class SkinStore {

    private static final int MAX_HISTORY = 20;
    private static final int MAX_NAME = 40;

    /** @param collection vacío si no está en ninguna */
    public record Design(String id, String name, boolean slim, boolean favourite, String collection, String modified) {

        public Design {
            if (!id.matches("[0-9a-f]{1,32}")) {
                throw new IllegalArgumentException("Identificador no válido: " + id);
            }
            name = name.strip();
            collection = collection == null ? "" : collection.strip();
            if (name.isEmpty() || name.length() > MAX_NAME || collection.length() > MAX_NAME) {
                throw new IllegalArgumentException("El nombre debe tener entre 1 y " + MAX_NAME + " caracteres");
            }
        }

        public Design with(String newName, String newCollection, boolean newFavourite) {
            return new Design(id, newName, slim, newFavourite, newCollection, modified);
        }
    }

    private record Document(int format, List<Design> designs) {
    }

    private final AppPaths paths;
    private final List<Design> designs;

    public SkinStore(AppPaths paths) throws IOException {
        this.paths = paths;
        this.designs = new ArrayList<>(JsonFiles.read(library(), Document.class).map(Document::designs).orElse(List.of()));
    }

    /** Las modificadas hace menos, primero. */
    public List<Design> all() {
        return designs.stream().sorted(Comparator.comparing(Design::modified).reversed()).toList();
    }

    public List<String> collections() {
        return designs.stream().map(Design::collection).filter(c -> !c.isEmpty()).distinct().sorted().toList();
    }

    public Design find(String id) {
        return designs.stream().filter(d -> d.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No existe el diseño " + id));
    }

    public SkinImage image(Design design) throws IOException {
        return SkinImage.read(file(design));
    }

    public Design create(String name, boolean slim, String collection, SkinImage image) throws IOException {
        Design design = new Design(UUID.randomUUID().toString().substring(0, 8), name, slim, false, collection, Instant.now().toString());
        Files.createDirectories(folder());
        JsonFiles.writeAtomically(file(design), image.png());
        designs.add(design);
        write();
        return design;
    }

    public Design duplicate(Design design) throws IOException {
        String name = design.name().length() > MAX_NAME - 8 ? design.name() : design.name() + " (copia)";
        return create(name, design.slim(), design.collection(), image(design));
    }

    /** Guarda el dibujo. El anterior pasa al historial si era distinto. */
    public Design save(Design design, SkinImage image, boolean slim) throws IOException {
        SkinImage before = image(design);
        if (before.equals(image) && design.slim() == slim) {
            return design;
        }
        if (!before.equals(image)) {
            Path history = history(design);
            Files.createDirectories(history);
            long stamp = System.currentTimeMillis();
            while (Files.exists(history.resolve(stamp + ".png"))) {
                stamp++;
            }
            Files.move(file(design), history.resolve(stamp + ".png"));
            JsonFiles.writeAtomically(file(design), image.png());
            List<Path> old = versions(design);
            for (Path extra : old.subList(Math.min(old.size(), MAX_HISTORY), old.size())) {
                Files.deleteIfExists(extra);
            }
        }
        return replace(new Design(design.id(), design.name(), slim, design.favourite(), design.collection(), Instant.now().toString()));
    }

    /** Cambia nombre, colección o favorito. */
    public Design replace(Design design) throws IOException {
        designs.set(designs.indexOf(find(design.id())), design);
        write();
        return design;
    }

    /** Versiones anteriores, primero la más reciente. El nombre del archivo es la fecha en milisegundos. */
    public List<Path> versions(Design design) throws IOException {
        if (!Files.isDirectory(history(design))) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(history(design))) {
            return files.filter(f -> f.getFileName().toString().matches("\\d+\\.png")).sorted(Comparator.reverseOrder()).toList();
        }
    }

    public void delete(Design design) throws IOException {
        DataCleaner.deleteInside(paths, history(design));
        Files.deleteIfExists(file(design));
        designs.removeIf(d -> d.id().equals(design.id()));
        write();
    }

    private void write() throws IOException {
        JsonFiles.write(library(), new Document(1, List.copyOf(designs)));
    }

    private Path folder() {
        return paths.root().resolve("skins");
    }

    private Path library() {
        return folder().resolve("library.json");
    }

    private Path file(Design design) {
        return folder().resolve(design.id() + ".png");
    }

    private Path history(Design design) {
        return folder().resolve("history").resolve(design.id());
    }
}
