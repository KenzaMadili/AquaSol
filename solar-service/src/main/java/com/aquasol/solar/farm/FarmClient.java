package com.aquasol.solar.farm;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Forwards the caller JWT to Farm Service, which returns only farms owned by that user. */
@Component
public class FarmClient implements FarmDirectory {
    private final RestClient client;

    public FarmClient(@Value("${farm.service.base-url:http://localhost:8082}") String baseUrl) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
    }

    @Override
    public List<Long> farmIdsOf(String authorization) {
        try {
            FarmSummary[] farms = client.get().uri("/api/farms")
                    .header("Authorization", authorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new FarmServiceException("Farm Service returned HTTP " + response.getStatusCode().value(),
                                response.getStatusCode().value());
                    }).body(FarmSummary[].class);
            if (farms == null) return List.of();
            return Arrays.stream(farms).map(FarmSummary::id).filter(Objects::nonNull).toList();
        } catch (FarmServiceException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new FarmServiceException("Farm Service is unavailable", 503);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record FarmSummary(Long id) { }
}
