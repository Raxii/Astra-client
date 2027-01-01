package kaldrun.launcher.game;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Fragmentos reducidos con la misma estructura que publican Mojang y Fabric. */
class VersionFileTest {

    private static final Path LIBRARIES = Path.of("C:\\datos\\libraries");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static String library(String name, String path, String extra) {
        return """
                {"name":"%s"%s,"downloads":{"artifact":{"path":"%s","sha1":"aa","size":1,
                 "url":"https://libraries.minecraft.net/%s"}}}""".formatted(name, extra, path, path);
    }

    private static List<String> modules(List<VersionFile.Library> libraries) {
        return libraries.stream().map(VersionFile.Library::module).toList();
    }

    @Test
    void keepsOnlyWindowsX64Libraries() {
        JsonObject version = json("{\"libraries\":[" + String.join(",",
                library("g:comun:1", "comun.jar", ""),
                library("g:n:1:natives-windows", "w.jar", ",\"rules\":[{\"action\":\"allow\",\"os\":{\"name\":\"windows\"}}]"),
                library("g:n:1:natives-windows-arm64", "arm.jar", ",\"rules\":[{\"action\":\"allow\",\"os\":{\"name\":\"windows\"}}]"),
                library("g:n:1:natives-windows-x86", "x86.jar", ",\"rules\":[{\"action\":\"allow\",\"os\":{\"name\":\"windows\"}}]"),
                library("g:mac:1", "mac.jar", ",\"rules\":[{\"action\":\"allow\",\"os\":{\"name\":\"osx\"}}]"),
                library("g:nomac:1", "nomac.jar", ",\"rules\":[{\"action\":\"allow\"},{\"action\":\"disallow\",\"os\":{\"name\":\"osx\"}}]"))
                + "]}");
        assertEquals(List.of("g:comun", "g:n:natives-windows", "g:nomac"),
                modules(VersionFile.mojangLibraries(version, LIBRARIES)));
    }

    @Test
    void fabricLibraryReplacesMojangOne() {
        JsonObject mojang = json("{\"libraries\":[" + library("org.ow2.asm:asm:9.3", "asm-9.3.jar", "") + ","
                + library("g:otra:1", "otra.jar", "") + "]}");
        JsonObject fabric = json("""
                {"libraries":[{"name":"org.ow2.asm:asm:9.10","url":"https://maven.fabricmc.net/","sha1":"bb"}]}""");
        var merged = VersionFile.merge(VersionFile.mojangLibraries(mojang, LIBRARIES),
                VersionFile.fabricLibraries(fabric, LIBRARIES));
        assertEquals(List.of("org.ow2.asm:asm", "g:otra"), modules(merged));
        assertEquals("https://maven.fabricmc.net/org/ow2/asm/asm/9.10/asm-9.10.jar",
                merged.getFirst().download().uri().toString());
    }

    @Test
    void readsOldNativesAndArguments() {
        JsonObject version = json("""
                {"minecraftArguments":"--username ${auth_player_name} --version ${version_name}",
                 "libraries":[{"name":"t:twitch:1","natives":{"windows":"natives-windows-${arch}"},
                 "downloads":{"classifiers":{"natives-windows-64":{"path":"t64.jar","sha1":"aa","size":1,
                 "url":"https://libraries.minecraft.net/t64.jar"}}}}]}""");
        assertEquals(List.of(), VersionFile.mojangLibraries(version, LIBRARIES));
        assertEquals(LIBRARIES.resolve("t64.jar"),
                VersionFile.nativeLibraries(version, LIBRARIES).getFirst().target());
        assertEquals(List.of("--username", "${auth_player_name}", "--version", "${version_name}"),
                VersionFile.arguments(version, "game"));
        assertEquals(List.of("-Djava.library.path=${natives_directory}", "-cp", "${classpath}"),
                VersionFile.arguments(version, "jvm"));
    }

    @Test
    void rejectsLibraryPathOutsideFolder() {
        JsonObject version = json("{\"libraries\":[" + library("g:mala:1", "../../fuera.jar", "") + "]}");
        assertThrows(IllegalArgumentException.class, () -> VersionFile.mojangLibraries(version, LIBRARIES));
    }

    @Test
    void skipsOptionalFeatures() {
        JsonObject version = json("""
                {"arguments":{"jvm":["-a",{"rules":[{"action":"allow","os":{"arch":"x86"}}],"value":["-x86"]},
                 {"rules":[{"action":"allow","os":{"name":"windows"}}],"value":"-win"}],
                 "game":["--b",{"rules":[{"action":"allow","features":{"is_demo_user":true}}],"value":"--demo"}]}}""");
        assertEquals(List.of("-a", "-win"), VersionFile.arguments(version, "jvm"));
        assertEquals(List.of("--b"), VersionFile.arguments(version, "game"));
    }
}
