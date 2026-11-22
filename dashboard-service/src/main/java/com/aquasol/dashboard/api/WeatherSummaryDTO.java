package com.aquasol.dashboard.api;

import java.time.Instant;

public record WeatherSummaryDTO(
        String location,
        Double temperature,
        Integer humidity,
        Double windSpeed,
        Double precipitation,
        String weatherCondition,
        Instant observedAt,
        String source) {
}
