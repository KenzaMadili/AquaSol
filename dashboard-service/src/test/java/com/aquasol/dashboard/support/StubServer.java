package com.aquasol.dashboard.support;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Faux services pour les tests d integration : un vrai serveur HTTP local (JDK), qui repond ce qu on lui dit
 * par chemin (la query string est ignoree). Permet de tester les vrais clients, les delais et la transmission du JWT.
 * Un chemin non declare repond 404, comme un service qui n a pas la donnee.
 */
public final class StubServer {

    private record Stub(int status, String body, long delayMs) {
    }

    private final HttpServer server;
    private final Map<String, Stub> stubs = new ConcurrentHashMap<>();
    private final Map<String, String> authorizations = new ConcurrentHashMap<>();

    public StubServer() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", this::handle);
        server.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "stub-server");
            t.setDaemon(true);
            return t;
        }));
        server.start();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public void stub(String path, int status, String body) {
        stub(path, status, body, 0);
    }

    public void stub(String path, int status, String body, long delayMs) {
        stubs.put(path, new Stub(status, body, delayMs));
    }

    public void clear() {
        stubs.clear();
        authorizations.clear();
    }

    /** L en-tete Authorization recu sur ce chemin (null si jamais appele). */
    public String authorizationSeenOn(String path) {
        return authorizations.get(path);
    }

    public void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            if (auth != null) {
                authorizations.put(path, auth);
            }
            Stub stub = stubs.get(path);
            if (stub == null) {
                respond(exchange, 404, "{}");
                return;
            }
            if (stub.delayMs() > 0) {
                try {
                    Thread.sleep(stub.delayMs());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            respond(exchange, stub.status(), stub.body());
        } finally {
            exchange.close();
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
