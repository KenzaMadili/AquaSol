
package com.aquasol.irrigation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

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
                    .header(
                            HttpHeaders.AUTHORIZATION,
                            authorizationHeader
                    )
                    .retrieve()
                    .toBodilessEntity();

            log.info("Farm Service ownership verification successful.");

        } catch (RestClientResponseException exception) {

            log.error(
                    "Farm Service returned HTTP status: {}",
                    exception.getStatusCode()
            );

            throw new ResponseStatusException(
                    exception.getStatusCode(),
                    "Farm Service could not verify the requested parcel."
            );
        }
    }
}
