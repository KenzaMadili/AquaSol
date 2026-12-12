
package com.aquasol.irrigation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Component
public class FarmServiceClient {

    private static final Logger log =
            LoggerFactory.getLogger(FarmServiceClient.class);

    private final RestClient restClient;

    public FarmServiceClient(
            RestClient.Builder builder,
            @Value("${services.farm.base-url:http://localhost:8082}")
            String farmServiceUrl) {

        this.restClient = builder
                .baseUrl(farmServiceUrl)
                .build();

        log.info("Farm Service URL configured: {}", farmServiceUrl);
    }

    public void verifyParcelOwnership(
            Long farmId,
            Long parcelId,
            String authorizationHeader) {

        log.info(
                "Calling Farm Service to verify farmId={}, parcelId={}",
                farmId,
                parcelId
        );

        try {
            restClient.get()
                    .uri(
                            "/api/farms/{farmId}/parcels/{parcelId}",
                            farmId,
                            parcelId
                    )
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Farm Service ownership verification successful.");

        } catch (RestClientResponseException exception) {

            log.error(
                    "Farm Service returned HTTP status: {}",
                    exception.getStatusCode()
            );

            throw new ResponseStatusException(
                    mapUpstreamStatus(exception.getStatusCode()),
                    "Farm Service could not verify the requested parcel."
            );
        } catch (ResourceAccessException exception) {
            throw unavailable("Farm Service is unavailable.", exception);
        }
    }

    public ParcelInfo getParcel(
            Long farmId,
            Long parcelId,
            String authorizationHeader) {

        log.info(
                "Retrieving parcel information: farmId={}, parcelId={}",
                farmId,
                parcelId
        );

        try {
            return restClient.get()
                    .uri(
                            "/api/farms/{farmId}/parcels/{parcelId}",
                            farmId,
                            parcelId
                    )
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(ParcelInfo.class);

        } catch (RestClientResponseException exception) {

            log.error(
                    "Unable to retrieve parcel. HTTP status: {}",
                    exception.getStatusCode()
            );

            throw new ResponseStatusException(
                    mapUpstreamStatus(exception.getStatusCode()),
                    "Unable to retrieve parcel information."
            );
        } catch (ResourceAccessException exception) {
            throw unavailable("Farm Service is unavailable.", exception);
        }
    }

    /** Parcels of a farm; the Farm Service answers 404/403 when the farm is not the caller's. */
    public List<ParcelInfo> listParcels(Long farmId, String authorizationHeader) {
        try {
            List<ParcelInfo> parcels = restClient.get()
                    .uri("/api/farms/{farmId}/parcels", farmId)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return parcels == null ? List.of() : parcels;
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(mapUpstreamStatus(exception.getStatusCode()), "Unable to retrieve parcels.");
        } catch (ResourceAccessException exception) {
            throw unavailable("Farm Service is unavailable.", exception);
        }
    }

    /** Finds a parcel only inside farms returned for the authenticated owner. */
    public ParcelInfo findOwnedParcel(Long parcelId, String authorizationHeader) {
        List<FarmInfo> farms;
        try {
            farms = restClient.get()
                    .uri("/api/farms")
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(mapUpstreamStatus(exception.getStatusCode()), "Unable to retrieve owned farms.");
        } catch (ResourceAccessException exception) {
            throw unavailable("Farm Service is unavailable.", exception);
        }

        if (farms == null) return null;
        for (FarmInfo farm : farms) {
            try {
                ParcelInfo parcel = getParcel(farm.id(), parcelId, authorizationHeader);
                if (parcel != null && parcelId.equals(parcel.id())) return parcel;
            } catch (ResponseStatusException exception) {
                if (exception.getStatusCode().value() != 404) throw exception;
            }
        }
        return null;
    }

    private ResponseStatusException unavailable(String message, Exception cause) {
        return new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, message, cause);
    }

    private org.springframework.http.HttpStatusCode mapUpstreamStatus(org.springframework.http.HttpStatusCode status) {
        if (status.value() == 401 || status.value() == 403 || status.value() == 404) return status;
        return org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
    }

    public record FarmInfo(Long id, String name, String location, BigDecimal areaHectares, Long ownerId) {}

    public record ParcelInfo(
            Long id,
            Long farmId,
            String name,
            String location,
            BigDecimal areaHectares
    ) {}
}
