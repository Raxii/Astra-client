package kaldrun.launcher.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * Descargas verificadas. Sólo admite HTTPS y los orígenes oficiales, y ningún archivo llega a su
 * destino sin que coincidan tamaño y hash. Se cancela interrumpiendo el hilo que la invoca.
 */
public final class Downloader {

    private static final Set<String> HOSTS = Set.of(
            "piston-meta.mojang.com", "piston-data.mojang.com", "launcher.mojang.com",
            "launchermeta.mojang.com", "libraries.minecraft.net",
            "resources.download.minecraft.net", "meta.fabricmc.net", "maven.fabricmc.net",
            "api.adoptium.net", "github.com", "api.modrinth.com", "cdn.modrinth.com",
            // Los otros orígenes que Modrinth admite dentro de un modpack.
            "raw.githubusercontent.com", "gitlab.com",
            // La skin del jugador conectado.
            "sessionserver.mojang.com", "textures.minecraft.net");
    private static final int PARALLEL = 12;
    private static final int ATTEMPTS = 3;
    private static final int MAX_TEXT = 16 * 1024 * 1024;

    private final HttpClient http;
    private final Predicate<URI> allowed;

    public Downloader(HttpClient http) {
        this(http, uri -> "https".equals(uri.getScheme()) && HOSTS.contains(uri.getHost()));
    }

    /** Para pruebas contra un servidor local. */
    Downloader(HttpClient http, Predicate<URI> allowed) {
        this.http = http;
        this.allowed = allowed;
    }

    /** Descarga un documento de texto, normalmente JSON. */
    public String text(String address) throws IOException {
        URI uri = check(URI.create(address));
        return retrying(uri, () -> {
            try (InputStream in = open(uri, 0).body()) {
                byte[] body = in.readNBytes(MAX_TEXT + 1);
                if (body.length > MAX_TEXT) {
                    throw new IOException("Respuesta demasiado grande: " + uri);
                }
                return new String(body, StandardCharsets.UTF_8);
            }
        });
    }

    /** Contenido pequeño que no se guarda, como una imagen. */
    public byte[] bytes(String address, int limit) throws IOException {
        URI uri = check(URI.create(address));
        try (InputStream in = open(uri, 0).body()) {
            byte[] body = in.readNBytes(limit + 1);
            if (body.length > limit) {
                throw new IOException("Archivo demasiado grande: " + uri);
            }
            return body;
        }
    }

    /**
     * Descarga un archivo que se puede interrumpir y continuar: lo recibido queda en {@code <destino>.part}. El hash se
     * comprueba siempre sobre el archivo completo.
     *
     * @param received recibe los bytes acumulados, incluidos los de intentos anteriores
     */
    public void fetchResumable(Download d, java.util.function.LongConsumer received) throws IOException {
        check(d.uri());
        if (isPresent(d, true)) {
            received.accept(d.size());
            return;
        }
        Files.createDirectories(d.target().getParent());
        Path part = d.target().resolveSibling(d.target().getFileName() + ".part");
        long have = Files.exists(part) ? Files.size(part) : 0;
        if (d.size() < 0 || have < d.size()) {
            HttpResponse<InputStream> response = open(d.uri(), have);
            boolean append = response.statusCode() == 206; // si no, el servidor envía el archivo desde el principio
            have = append ? have : 0;
            try (InputStream in = response.body(); var out = Files.newOutputStream(part, StandardOpenOption.CREATE,
                    append ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING)) {
                byte[] buffer = new byte[64 * 1024];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new InterruptedIOException("Descarga interrumpida");
                    }
                    have += n;
                    if (d.size() >= 0 && have > d.size()) {
                        break;
                    }
                    out.write(buffer, 0, n);
                    received.accept(have);
                }
            }
        }
        if (!isPresent(new Download(d.uri(), part, d.algorithm(), d.hash(), d.size()), true)) {
            if (d.size() < 0 || have >= d.size()) {
                Files.deleteIfExists(part); // completo pero distinto: no sirve para continuar
                throw new IOException("El archivo descargado no supera la verificación y se ha rechazado: " + d.uri());
            }
            throw new IOException("La descarga se cortó: " + d.uri());
        }
        Files.move(part, d.target(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /**
     * Obtiene los archivos que falten.
     *
     * @param verifyExisting si es cierto comprueba también el hash de los ya presentes y repara los dañados
     */
    public void fetchAll(Collection<Download> downloads, boolean verifyExisting, String stage, Progress progress)
            throws IOException {
        // Varias entradas pueden compartir archivo, por ejemplo recursos con el mismo contenido.
        Map<Path, Download> unique = new LinkedHashMap<>();
        for (Download d : downloads) {
            check(d.uri());
            unique.putIfAbsent(d.target(), d);
        }
        long total = unique.values().stream().mapToLong(d -> Math.max(d.size(), 1)).sum();
        AtomicLong done = new AtomicLong();
        progress.update(stage, 0, total);

        ExecutorService pool = Executors.newFixedThreadPool(PARALLEL, Thread.ofVirtual().factory());
        try {
            var completion = new ExecutorCompletionService<Void>(pool);
            List<Future<Void>> pending = new ArrayList<>();
            for (Download d : unique.values()) {
                pending.add(completion.submit(() -> {
                    if (!isPresent(d, verifyExisting)) {
                        retrying(d.uri(), () -> {
                            fetch(d);
                            return null;
                        });
                    }
                    progress.update(stage, done.addAndGet(Math.max(d.size(), 1)), total);
                    return null;
                }));
            }
            for (int i = 0; i < pending.size(); i++) {
                completion.take().get();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Descarga cancelada");
        } catch (ExecutionException e) {
            if (e.getCause() instanceof IOException io) {
                throw io;
            }
            throw new IOException(e.getCause());
        } finally {
            pool.shutdownNow();
            pool.close();
        }
    }

    /** Comprobación rápida (existencia y tamaño) o completa (hash). */
    public static boolean isPresent(Download d, boolean verifyHash) throws IOException {
        if (!Files.isRegularFile(d.target()) || d.size() >= 0 && Files.size(d.target()) != d.size()) {
            return false;
        }
        if (!verifyHash) {
            return true;
        }
        MessageDigest digest = digest(d.algorithm());
        try (InputStream in = Files.newInputStream(d.target())) {
            byte[] buffer = new byte[64 * 1024];
            for (int n; (n = in.read(buffer)) > 0; ) {
                digest.update(buffer, 0, n);
            }
        }
        return matches(digest, d);
    }

    private void fetch(Download d) throws IOException {
        Files.createDirectories(d.target().getParent());
        Path part = d.target().resolveSibling(d.target().getFileName() + ".part");
        try {
            MessageDigest digest = digest(d.algorithm());
            long size = 0;
            try (InputStream in = open(d.uri(), 0).body(); var out = Files.newOutputStream(part)) {
                byte[] buffer = new byte[64 * 1024];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    size += n;
                    if (d.size() >= 0 && size > d.size()) {
                        break;
                    }
                    digest.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
            }
            if (d.size() >= 0 && size != d.size() || !matches(digest, d)) {
                throw new IOException("El archivo descargado no supera la verificación: " + d.uri());
            }
            Files.move(part, d.target(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(part);
        }
    }

    /** @param from primer byte que se pide; el servidor puede ignorarlo y responder 200 */
    private HttpResponse<InputStream> open(URI uri, long from) throws IOException {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(60))
                .header("User-Agent", "kaldrun-launcher");
        if (from > 0) {
            request.header("Range", "bytes=" + from + "-");
        }
        HttpResponse<InputStream> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Descarga cancelada");
        }
        if (response.statusCode() != 200 && !(from > 0 && response.statusCode() == 206)) {
            response.body().close();
            throw new IOException("El servidor respondió " + response.statusCode() + " para " + uri);
        }
        return response;
    }

    private URI check(URI uri) throws IOException {
        if (!allowed.test(uri)) {
            throw new IOException("Origen de descarga no permitido: " + uri);
        }
        return uri;
    }

    private interface Action<T> {
        T run() throws IOException;
    }

    private static <T> T retrying(URI uri, Action<T> action) throws IOException {
        for (int attempt = 1; ; attempt++) {
            try {
                return action.run();
            } catch (InterruptedIOException e) {
                throw e;
            } catch (IOException e) {
                if (attempt == ATTEMPTS || Thread.currentThread().isInterrupted()) {
                    throw new IOException(e instanceof java.net.ConnectException || e instanceof java.net.http.HttpTimeoutException
                            ? "No hay conexión con " + uri.getHost() + "."
                            : "No se pudo descargar " + uri + ": " + e.getMessage(), e);
                }
                try {
                    Thread.sleep(400L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new InterruptedIOException("Descarga cancelada");
                }
            }
        }
    }

    private static boolean matches(MessageDigest digest, Download d) {
        return HexFormat.of().formatHex(digest.digest()).equalsIgnoreCase(d.hash());
    }

    private static MessageDigest digest(String algorithm) {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
