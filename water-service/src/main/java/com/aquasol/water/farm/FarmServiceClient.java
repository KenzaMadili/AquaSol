package com.aquasol.water.farm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Vérifie l'accès à une ferme auprès du service qui en est propriétaire. */
@Component
public class FarmServiceClient {
    private final RestClient client;

    public FarmServiceClient(@Value("${services.farm.base-url:http://localhost:8082}") String baseUrl) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
    }

    public void verifyFarmAccess(Long farmId, String authorization) {
        if (farmId == null || farmId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "farmId doit être positif.");
        }
        try {
            client.get().uri("/api/farms/{farmId}", farmId)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 404) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ferme introuvable.");
            if (status == 401 || status == 403) throw new ResponseStatusException(HttpStatus.valueOf(status), "Accès à cette ferme refusé.");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Farm Service indisponible.");
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Farm Service indisponible.");
        }
    }
}
