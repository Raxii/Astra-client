package kaldrun.launcher.content;

import com.sun.net.httpserver.HttpServer;
import kaldrun.launcher.content.DownloadQueue.Job;
import kaldrun.launcher.content.DownloadQueue.State;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.net.Download;
import kaldrun.launcher.net.LocalDownloader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Servidor local que envía despacio y admite continuar desde un punto, como el de Modrinth. */
class DownloadQueueTest {

    private final byte[] content = new byte[600_000];
    private final List<Long> starts = new CopyOnWriteArrayList<>();
    private volatile int delay = 15;
    private HttpServer server;
    private AppPaths paths;
    private DownloadQueue queue;
    private Path installed;

    @BeforeEach
    void setUp() throws IOException {
        new Random(1).nextBytes(content);
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", exchange -> {
            String range = exchange.getRequestHeaders().getFirst("Range");
            int from = range == null ? 0 : Integer.parseInt(range.replaceAll("\\D", ""));
            starts.add((long) from);
            try (exchange) {
                exchange.sendResponseHeaders(from == 0 ? 200 : 206, content.length - from);
                for (int i = from; i < content.length; i += 20_000) {
                    exchange.getResponseBody().write(content, i, Math.min(20_000, content.length - i));
                    exchange.getResponseBody().flush();
                    Thread.sleep(delay);
                }
            } catch (InterruptedException | IOException e) {
                // el cliente se ha ido
            }
        });
        server.start();
        paths = AppPaths.forCurrentUser("q" + UUID.randomUUID().toString().substring(0, 8));
        paths.createRoot();
        queue = new DownloadQueue(paths, LocalDownloader.create());
        installed = paths.root().resolve("instalado.bin");
    }

    @AfterEach
    void tearDown() {
        queue.close();
        server.stop(0);
    }

    private Job add(String title, String hash) {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/a";
        return queue.add(title, (folder, job) -> {
            job.fetch(List.of(Download.sha512(url, folder.resolve("a.bin"), hash, content.length)));
            job.install();
            Files.move(folder.resolve("a.bin"), installed);
        });
    }

    private String hash() throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(content));
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + 15_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, "tiempo agotado");
            Thread.sleep(5);
        }
    }

    private long leftovers() throws IOException {
        Path root = paths.temp().resolve("hub");
        if (Files.notExists(root)) {
            return 0;
        }
        try (var files = Files.walk(root)) {
            return files.filter(Files::isRegularFile).count();
        }
    }

    @Test
    void pausedDownloadContinuesWhereItStopped() throws Exception {
        Job job = add("A", hash());
        await(() -> job.done() > 100_000);
        queue.pause(job);
        assertEquals(State.PAUSED, job.state());
        long before = job.done();
        Thread.sleep(150);
        assertTrue(job.done() - before < 50_000, "sigue descargando en pausa");
        queue.resume(job);
        await(() -> job.state() == State.DONE);
        assertArrayEquals(content, Files.readAllBytes(installed));
        assertEquals(2, starts.size());
        assertTrue(starts.get(1) >= 100_000, "no continuó: " + starts);
        assertEquals(0, leftovers());
    }

    @Test
    void cancelledDownloadInstallsNothingAndTheNextOneStarts() throws Exception {
        Job first = add("A", hash());
        Job second = add("B", hash());
        await(() -> first.done() > 0);
        assertEquals(State.WAITING, second.state());
        queue.cancel(first);
        await(() -> second.state() == State.RUNNING);
        assertFalse(Files.exists(installed));
        delay = 0;
        await(() -> second.state() == State.DONE);
        assertEquals(State.CANCELLED, first.state());
        assertEquals(0, leftovers());
        assertEquals(List.of("B", "A"), new DownloadQueue(paths, LocalDownloader.create()).history().stream()
                .map(DownloadQueue.Past::title).toList());
    }

    @Test
    void corruptFileIsRejected() throws Exception {
        delay = 0;
        char[] wrong = new char[128];
        Arrays.fill(wrong, 'a');
        Job job = add("A", new String(wrong));
        await(() -> job.state() == State.FAILED);
        assertTrue(job.error().contains("verificación"), job.error());
        assertFalse(Files.exists(installed));
        assertEquals(0, leftovers());
    }
}
