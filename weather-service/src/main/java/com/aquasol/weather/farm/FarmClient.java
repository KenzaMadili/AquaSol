package com.aquasol.weather.farm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class FarmClient {
    private final RestClient client;

    public FarmClient(RestClient.Builder builder, @Value("${farm.service.base-url:http://localhost:8082}") String baseUrl) {
        this.client = builder.baseUrl(baseUrl).build();
    }

    public FarmResponseDTO getFarm(long farmId, String authorization) {
        try {
            return client.get().uri("/api/farms/{id}", farmId)
                    .header("Authorization", authorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new FarmServiceException("Farm Service returned HTTP " + response.getStatusCode().value(),
                                response.getStatusCode().value());
                    }).body(FarmResponseDTO.class);
        } catch (FarmServiceException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new FarmServiceException("Farm Service is unavailable", 503);
        }
    }
}
