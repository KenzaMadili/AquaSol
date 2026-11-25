package com.aquasol.weather.dto;

import java.time.Instant;

/** Stable internal contract; it deliberately contains no provider credentials or raw JSON. */
public record CurrentWeatherDTO(
        String location,
        double latitude,
        double longitude,
        double temperature,
        Integer humidity,
        Double windSpeed,
        Double precipitation,
        String weatherCondition,
        Instant observedAt,
        Instant retrievedAt,
        String source
) {
}
