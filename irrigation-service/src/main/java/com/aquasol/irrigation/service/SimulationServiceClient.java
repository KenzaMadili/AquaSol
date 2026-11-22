
package com.aquasol.irrigation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Component
public class SimulationServiceClient {

    private static final Logger log =
            LoggerFactory.getLogger(SimulationServiceClient.class);

    private final RestClient restClient;

    public SimulationServiceClient(
            RestClient.Builder builder,
            @Value("${services.simulation.base-url:http://localhost:8087}")
            String simulationServiceUrl) {

        this.restClient = builder
                .baseUrl(simulationServiceUrl)
                .build();

        log.info("Simulation Service URL configured: {}", simulationServiceUrl);
    }

    public SoilMoistureInfo getSoilMoisture(Long parcelId) {

        log.info("Retrieving soil moisture for parcelId={}", parcelId);

        try {
            return restClient.get()
                    .uri("/api/simulation/soil/moisture/{parcelId}", parcelId)
                    .retrieve()
                    .body(SoilMoistureInfo.class);

        } catch (RestClientResponseException exception) {

            log.error(
                    "Simulation Service returned HTTP status: {}",
                    exception.getStatusCode()
            );

            throw new ResponseStatusException(
                    exception.getStatusCode().value() == 404 || exception.getStatusCode().value() == 401
                            || exception.getStatusCode().value() == 403
                            ? exception.getStatusCode() : org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to retrieve soil moisture information."
            );
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Soil measurement service is unavailable.", exception
            );
        }
    }

    public record SoilMoistureInfo(
            Long parcelId,
            double moisturePercent,
            Instant generatedAt
    ) {}
}
