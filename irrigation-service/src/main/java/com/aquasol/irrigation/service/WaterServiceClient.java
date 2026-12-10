package com.aquasol.irrigation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Component
public class WaterServiceClient {
    private static final Logger log = LoggerFactory.getLogger(WaterServiceClient.class);
    private final RestClient restClient;

    public WaterServiceClient(RestClient.Builder builder,
                              @Value("${services.water.base-url:http://localhost:8083}") String baseUrl) {
        restClient = builder.baseUrl(baseUrl).build();
    }

    /** Gets availability from a reservoir explicitly associated with the requested farm. */
    public Optional<WaterAvailabilityInfo> getAvailability(Long farmId, String authorization) {
        try {
            List<ReservoirInfo> reservoirs = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/water/reservoirs")
                            .queryParam("farmId", farmId).build())
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            if (reservoirs == null || reservoirs.isEmpty() || reservoirs.get(0).tankId() == null) {
                return Optional.empty();
            }
            return getAvailabilityForTank(reservoirs.get(0).tankId(), authorization);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 401 || exception.getStatusCode().value() == 403) {
                throw new ResponseStatusException(exception.getStatusCode(), "Water Service denied access.");
            }
            log.warn("Water reservoir lookup unavailable (HTTP {}).", exception.getStatusCode());
            return Optional.empty();
        } catch (ResourceAccessException exception) {
            log.warn("Water Service is unreachable; farm availability cannot be checked.");
            return Optional.empty();
        }
    }

    /** Compatibility path for existing callers that do not have a farm context. */
    public Optional<WaterAvailabilityInfo> getAvailability(String authorization) {
        return getAvailabilityForTank(null, authorization);
    }

    private Optional<WaterAvailabilityInfo> getAvailabilityForTank(String tankId, String authorization) {
        try {
            WaterAvailabilityInfo info = restClient.get()
                    .uri(uriBuilder -> {
                        var uri = uriBuilder.path("/api/water/availability");
                        if (tankId != null) uri.queryParam("tankId", tankId);
                        return uri.build();
                    })
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve().body(WaterAvailabilityInfo.class);
            return Optional.ofNullable(info);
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

    public record ReservoirInfo(Long id, String tankId, Long farmId, double capacityLiters,
                                double safetyReserveLiters, Instant updatedAt) { }

    public record WaterAvailabilityInfo(String tankId, Instant timestamp, double availableLiters,
                                        double safetyReserveLiters) {
        public WaterAvailabilityInfo(String tankId, Instant timestamp, double availableLiters) {
            this(tankId, timestamp, availableLiters, 0);
        }
    }
}
