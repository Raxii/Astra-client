package kaldrun.launcher.net;

import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.http.HttpClient;

/** Acceso de las demás pruebas a un {@link Downloader} limitado a este equipo. */
public final class LocalDownloader {

    private LocalDownloader() {
    }

    public static Downloader create() {
        return new Downloader(HttpClient.newHttpClient(), uri -> "127.0.0.1".equals(uri.getHost()));
    }

    /** Como un equipo sin conexión: todas las conexiones se rechazan. */
    public static Downloader offline() {
        return new Downloader(HttpClient.newBuilder().proxy(ProxySelector.of(new InetSocketAddress("127.0.0.1", 9))).build());
    }
}
