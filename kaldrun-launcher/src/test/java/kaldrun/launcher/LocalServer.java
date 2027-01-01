package kaldrun.launcher;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;

/** Servidor HTTP local con respuestas fijas que registra lo que recibe. */
public final class LocalServer implements AutoCloseable {

    public record Request(String method, String path, String authorization, String body) {
    }

    private record Answer(int status, byte[] body) {
    }

    public final List<Request> requests = new CopyOnWriteArrayList<>();
    private final Map<String, Deque<Answer>> answers = new ConcurrentHashMap<>();
    private final HttpServer server;

    public LocalServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                String path = exchange.getRequestURI().getPath();
                requests.add(new Request(exchange.getRequestMethod(), path, exchange.getRequestHeaders().getFirst("Authorization"),
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
                Deque<Answer> queue = answers.getOrDefault(path, new ArrayDeque<>(List.of(new Answer(404, new byte[0]))));
                Answer answer = queue.size() > 1 ? queue.poll() : queue.peek();
                exchange.sendResponseHeaders(answer.status(), answer.body().length == 0 ? -1 : answer.body().length);
                exchange.getResponseBody().write(answer.body());
            }
        });
        server.start();
    }

    public void answer(String path, int status, String body) {
        answers.put(path, new ConcurrentLinkedDeque<>(List.of(new Answer(status, body.getBytes(StandardCharsets.UTF_8)))));
    }

    /** Respuesta que se da una sola vez, antes de las ya puestas. */
    public void answerFirst(String path, int status, String body) {
        answers.get(path).addFirst(new Answer(status, body.getBytes(StandardCharsets.UTF_8)));
    }

    public String url(String path) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
