package kaldrun.launcher.net;

import kaldrun.launcher.LocalServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DownloaderTest {

    private static final String SHA1_HOLA = "99800b85d3383e3a2fb45eb7d0066a4879a9dad0";
    private static final Progress SILENT = (stage, done, total) -> { };

    @TempDir
    Path directory;
    private LocalServer server;
    private Downloader downloader;

    @BeforeEach
    void setUp() throws IOException {
        server = new LocalServer();
        server.answer("/a", 200, "hola");
        downloader = new Downloader(HttpClient.newHttpClient(), uri -> "127.0.0.1".equals(uri.getHost()));
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private Download file(String hash, long size) {
        return Download.sha1(server.url("/a"), directory.resolve("sub/a.txt"), hash, size);
    }

    @Test
    void downloadsOnceAndReusesValidFile() throws IOException {
        Download d = file(SHA1_HOLA, 4);
        downloader.fetchAll(List.of(d, d), false, "", SILENT);
        downloader.fetchAll(List.of(d), true, "", SILENT);
        assertEquals("hola", Files.readString(d.target()));
        assertEquals(1, server.requests.size());
    }

    @Test
    void repairReplacesCorruptFileOfSameSize() throws IOException {
        Download d = file(SHA1_HOLA, 4);
        Files.createDirectories(d.target().getParent());
        Files.writeString(d.target(), "mala");
        downloader.fetchAll(List.of(d), false, "", SILENT);
        assertEquals("mala", Files.readString(d.target()), "la comprobación rápida sólo mira el tamaño");
        downloader.fetchAll(List.of(d), true, "", SILENT);
        assertEquals("hola", Files.readString(d.target()));
    }

    @Test
    void wrongHashOrSizeLeavesNothingBehind() throws IOException {
        for (Download d : List.of(file("0".repeat(40), 4), file(SHA1_HOLA, 3), file(SHA1_HOLA, 5))) {
            assertThrows(IOException.class, () -> downloader.fetchAll(List.of(d), false, "", SILENT));
            try (var files = Files.list(d.target().getParent())) {
                assertEquals(0, files.count());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://libraries.minecraft.net/a.jar", "https://example.com/a.jar",
            "https://libraries.minecraft.net.example.com/a.jar", "file:///C:/Windows/win.ini"})
    void onlyAllowsOfficialHttpsSources(String address) {
        Downloader official = new Downloader(HttpClient.newHttpClient());
        IOException e = assertThrows(IOException.class, () -> official.text(address));
        assertTrue(e.getMessage().contains("no permitido"));
    }
}
