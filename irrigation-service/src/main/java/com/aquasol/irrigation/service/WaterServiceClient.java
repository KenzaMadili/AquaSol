package com.aquasol.irrigation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

@Component
public class WaterServiceClient {
    private static final Logger log = LoggerFactory.getLogger(WaterServiceClient.class);
    private final RestClient restClient;

    public WaterServiceClient(RestClient.Builder builder,
                              @Value("${services.water.base-url:http://localhost:8083}") String baseUrl) {
        restClient = builder.baseUrl(baseUrl).build();
    }

    public Optional<WaterAvailabilityInfo> getAvailability(String authorization) {
        try {
            return Optional.ofNullable(restClient.get().uri("/api/water/availability")
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve().body(WaterAvailabilityInfo.class));
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 401 || exception.getStatusCode().value() == 403) {
                throw new ResponseStatusException(exception.getStatusCode(), "Water Service denied access.");
            }
            log.warn("Water availability unavailable (HTTP {}).", exception.getStatusCode());
            return Optional.empty();
        } catch (ResourceAccessException exception) {
            log.warn("Water Service is unreachable; availability cannot be checked.");
            return Optional.empty();
        }
    }

    public record WaterAvailabilityInfo(String tankId, Instant timestamp, double availableLiters) {}
}
