package kaldrun.launcher.net;

import java.net.URI;
import java.nio.file.Path;

/**
 * Archivo que se debe obtener y comprobar.
 *
 * @param algorithm {@code SHA-1}, {@code SHA-256} o {@code SHA-512}, según lo que publique el origen
 * @param size      tamaño esperado en bytes, o -1 si el origen no lo publica
 */
public record Download(URI uri, Path target, String algorithm, String hash, long size) {

    public static Download sha1(String uri, Path target, String hash, long size) {
        return new Download(URI.create(uri), target, "SHA-1", hash, size);
    }

    public static Download sha256(String uri, Path target, String hash, long size) {
        return new Download(URI.create(uri), target, "SHA-256", hash, size);
    }

    public static Download sha512(String uri, Path target, String hash, long size) {
        return new Download(URI.create(uri), target, "SHA-512", hash, size);
    }
}
