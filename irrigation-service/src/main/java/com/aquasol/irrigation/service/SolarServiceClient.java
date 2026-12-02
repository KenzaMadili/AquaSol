package com.aquasol.irrigation.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;
import java.util.Optional;

/** Retrieves farm-scoped solar availability for an irrigation recommendation snapshot. */
@Component
public class SolarServiceClient {
    private static final Logger log = LoggerFactory.getLogger(SolarServiceClient.class);
    private final RestClient restClient;

    public SolarServiceClient(RestClient.Builder builder,
                              @Value("${services.solar.base-url:http://localhost:8085}") String baseUrl) {
        restClient = builder.baseUrl(baseUrl).build();
    }

    public Optional<SolarAvailabilityInfo> getFarmAvailability(Long farmId, String authorization) {
        try {
            return Optional.ofNullable(restClient.get()
                    .uri("/api/solar/farms/{farmId}/availability", farmId)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .body(SolarAvailabilityInfo.class));
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 401 || exception.getStatusCode().value() == 403) {
                throw new org.springframework.web.server.ResponseStatusException(
                        exception.getStatusCode(), "Solar Service denied access.");
            }
            log.warn("Solar availability unavailable (HTTP {}).", exception.getStatusCode());
            return Optional.empty();
        } catch (ResourceAccessException exception) {
            log.warn("Solar Service is unreachable; recommendation will continue without solar data.");
            return Optional.empty();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SolarAvailabilityInfo(
            Long farmId,
            int installationCount,
            int freshInstallationCount,
            String status,
            String reason,
            Double currentPowerWatts,
            String powerUnit,
            Double producedEnergyWh,
            String energyUnit,
            Double netAvailableEnergyWh,
            String netEnergyReason,
            Instant measuredAt,
            Instant periodStart,
            Instant periodEnd) { }
}
