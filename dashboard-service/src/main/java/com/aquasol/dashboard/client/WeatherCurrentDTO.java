package com.aquasol.dashboard.client;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Reponse de GET /api/weather/current?farmId=. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WeatherCurrentDTO(Long farmId, String location, Double temperature, Integer humidity, Double windSpeed,
        Double precipitation, String weatherCondition, Instant observedAt, String source) {
}
