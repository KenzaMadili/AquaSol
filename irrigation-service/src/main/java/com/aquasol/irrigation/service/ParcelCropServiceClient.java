
package com.aquasol.irrigation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.Instant;
import java.util.List;

@Component
public class ParcelCropServiceClient {

    private static final Logger log =
            LoggerFactory.getLogger(ParcelCropServiceClient.class);

    private final RestClient restClient;

    public ParcelCropServiceClient(
            RestClient.Builder builder,
            @Value("${services.farm.base-url:http://localhost:8082}")
            String farmServiceUrl) {

        this.restClient = builder
                .baseUrl(farmServiceUrl)
                .build();
    }

    public List<ParcelCropInfo> getParcelCrops(
            Long farmId,
            Long parcelId,
            String authorizationHeader) {

        log.info("Retrieving crops for farmId={}, parcelId={}", farmId, parcelId);

        try {
            List<ParcelCropInfo> crops = restClient.get()
                    .uri("/api/farms/{farmId}/parcels/{parcelId}/crops",
                            farmId, parcelId)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            return crops == null ? List.of() : crops;

        } catch (RestClientResponseException exception) {
            log.error("Farm Service returned HTTP status: {}",
                    exception.getStatusCode());

            throw new ResponseStatusException(
                    exception.getStatusCode(),
                    "Unable to retrieve parcel crop information."
            );
        } catch (ResourceAccessException exception) {
            log.error("Farm Service is unreachable while reading parcel crops.");
            throw new ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Farm Service is currently unavailable."
            );
        }
    }

    /** Culture en cours d'une parcelle : la plus recente au statut ACTIVE, ou null. */
    public static ParcelCropInfo activeCrop(List<ParcelCropInfo> crops) {
        if (crops == null) {
            return null;
        }
        return crops.stream()
                .filter(item -> "ACTIVE".equalsIgnoreCase(item.status()))
                .max(java.util.Comparator.comparing(item -> item.updatedAt() == null ? Instant.MIN : item.updatedAt()))
                .orElse(null);
    }

    public record ParcelCropInfo(
            Long id,
            Long parcelId,
            String cropName,
            LocalDate plantingDate,
            LocalDate expectedHarvestDate,
            String status,
            Instant createdAt,
            Instant updatedAt
    ) {}
}
