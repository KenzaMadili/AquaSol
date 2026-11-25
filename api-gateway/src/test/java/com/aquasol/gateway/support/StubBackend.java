package com.aquasol.gateway.support;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.net.InetSocketAddress;

import com.sun.net.httpserver.HttpServer;

/**
 * Faux microservice pour les tests : repond en JSON et memorise ce que la Gateway lui a envoye.
 * Aucune bibliotheque externe : c'est le serveur HTTP integre au JDK.
 * Un chemin qui se termine par /999 repond 404 avec le format d'erreur d'un service.
 */
public final class StubBackend implements AutoCloseable {

    private final HttpServer server;

    public volatile String lastMethod;
    public volatile String lastPath;
    public volatile String lastQuery;
    public volatile String lastAuthorization;
    public volatile String lastRequestId;
    public volatile String lastBody;

    public StubBackend(String name) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            lastMethod = exchange.getRequestMethod();
            lastPath = exchange.getRequestURI().getPath();
            lastQuery = exchange.getRequestURI().getQuery();
            lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
            lastRequestId = exchange.getRequestHeaders().getFirst("X-Request-Id");
            lastBody = new String(exchange.getRequestBody().readAllBytes(), UTF_8);

            boolean notFound = lastPath.endsWith("/999");
            String json = notFound
                    ? "{\"status\":404,\"error\":\"Not Found\",\"message\":\"introuvable chez " + name + "\"}"
                    : "{\"service\":\"" + name + "\",\"path\":\"" + lastPath + "\"}";
            byte[] bytes = json.getBytes(UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(notFound ? 404 : 200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
