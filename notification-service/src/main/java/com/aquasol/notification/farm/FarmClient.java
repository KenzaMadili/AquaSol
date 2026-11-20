package com.aquasol.notification.farm;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Appelle GET /api/farms du Farm Service avec le JWT de l utilisateur : il ne renvoie que SES exploitations. */
@Component
public class FarmClient implements FarmDirectory {

    private final RestClient client;

    public FarmClient(RestClient.Builder builder,
                      @Value("${farm.service.base-url:http://localhost:8082}") String baseUrl) {
        this.client = builder.baseUrl(baseUrl).build();
    }

    @Override
    public List<Long> farmIdsOf(String authorization) {
        try {
            FarmSummaryDTO[] farms = client.get().uri("/api/farms")
                    .header("Authorization", authorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new FarmServiceException("Farm Service returned HTTP " + response.getStatusCode().value(),
                                response.getStatusCode().value());
                    })
                    .body(FarmSummaryDTO[].class);
            if (farms == null) {
                return List.of();
            }
            return Arrays.stream(farms).map(FarmSummaryDTO::id).filter(Objects::nonNull).toList();
        } catch (FarmServiceException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new FarmServiceException("Farm Service is unavailable", 503);
        }
    }
}
