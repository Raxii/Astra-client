package kaldrun.launcher.game;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Localiza los JAR del cliente Fabric. Se distribuyen junto al launcher, en la carpeta {@code client},
 * y se pueden sustituir sin actualizar el launcher.
 */
public final class ClientMod {

    /** Fabric API con la que se compiló el mod y el hash que publica su repositorio Maven. */
    record FabricApi(String version, String sha256) {
    }

    /** Versiones de Minecraft con cliente propio, de la más nueva a la más antigua. */
    public static final List<String> VERSIONS = List.of("26.3", "1.21.11", "1.21.1", "1.20.1");

    private static final Map<String, FabricApi> COMPILED = Map.of(
            "26.3", new FabricApi("0.170.0+26.3",
                    "b09d2387498d66f1abaf68a88ad7d26e9f59d2a3eb75e6f7c4cd25b4972ce63b"),
            "1.21.11", new FabricApi("0.141.7+1.21.11",
                    "63bcf20cf433fd6eade427be0303827b0b84c2bc48669a40037276c5e339c6be"),
            "1.21.1", new FabricApi("0.116.19+1.21.1",
                    "45eaea339da225d036151f1781566fd57359679f565e4677e040e448617db86d"),
            "1.20.1", new FabricApi("0.92.13+1.20.1",
                    "a3800ddf4f17e659702a3dd3df7cf8422d7362be257bbe56770b530487f682ca"));

    private final Path directory;

    public ClientMod(Path directory) {
        this.directory = directory;
    }

    /** {@code kaldrun.client.dir} permite usar la compilación local durante el desarrollo. */
    public static ClientMod locate() {
        String override = System.getProperty("kaldrun.client.dir");
        if (override != null) {
            return new ClientMod(Path.of(override));
        }
        try {
            Path jar = Path.of(ClientMod.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return new ClientMod(jar.getParent().resolveSibling("client"));
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean isCompiledFor(String version) {
        return COMPILED.containsKey(version);
    }

    static FabricApi fabricApi(GameVersion version) {
        return COMPILED.get(version.id());
    }

    public static String fabricApiVersion(GameVersion version) {
        return fabricApi(version).version();
    }

    Path jarFor(GameVersion version) throws IOException {
        List<Path> found = new ArrayList<>();
        if (Files.isDirectory(directory)) {
            try (DirectoryStream<Path> jars = Files.newDirectoryStream(directory,
                    "kaldrun-fabric-mc" + version.id() + "-*.jar")) {
                jars.forEach(found::add);
            }
        }
        if (found.size() != 1) {
            throw new IOException("Se esperaba un cliente para Minecraft " + version + " en " + directory
                    + " y hay " + found.size() + ". Reinstala la aplicación.");
        }
        return found.getFirst();
    }
}
