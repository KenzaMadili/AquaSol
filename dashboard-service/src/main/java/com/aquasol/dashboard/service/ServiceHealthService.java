package com.aquasol.dashboard.service;

import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.aquasol.dashboard.api.ServiceHealthDTO;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

/** Sondes indépendantes : un service absent ne masque pas l'état des autres. */
@Service
public class ServiceHealthService {
    private static final Pattern STATUS = Pattern.compile("\\\"status\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private final Map<String, String> services;

    public ServiceHealthService(Environment environment) {
        Map<String, String> configured = new LinkedHashMap<>();
        for (String service : List.of("user", "farm", "water", "weather", "solar", "notification", "simulation", "irrigation", "dashboard", "gateway")) {
            String url = environment.getProperty("dashboard.health.services." + service);
            if (url != null && !url.isBlank()) configured.put(service, url);
        }
        this.services = Map.copyOf(configured);
    }

    public List<ServiceHealthDTO> snapshot() {
        Map<String, CompletableFuture<ServiceHealthDTO>> checks = new LinkedHashMap<>();
        services.forEach((name, baseUrl) -> checks.put(name,
                CompletableFuture.supplyAsync(() -> check(name, baseUrl))
                        .completeOnTimeout(new ServiceHealthDTO(name, "DOWN", Instant.now()), 1500, TimeUnit.MILLISECONDS)
                        .exceptionally(error -> new ServiceHealthDTO(name, "DOWN", Instant.now()))));
        return checks.values().stream().map(CompletableFuture::join).toList();
    }

    private ServiceHealthDTO check(String name, String baseUrl) {
        Instant checkedAt = Instant.now();
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) URI.create(baseUrl + "/actuator/health").toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(700);
            connection.setReadTimeout(700);
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) return new ServiceHealthDTO(name, "DOWN", checkedAt);
            String body = new String(connection.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            Matcher matcher = STATUS.matcher(body);
            return new ServiceHealthDTO(name, matcher.find() && "UP".equalsIgnoreCase(matcher.group(1)) ? "UP" : "DOWN", checkedAt);
        } catch (Exception ignored) {
            return new ServiceHealthDTO(name, "DOWN", checkedAt);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
