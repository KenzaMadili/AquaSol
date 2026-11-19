package com.aquasol.weather.dto;

import java.time.Instant;
import java.util.List;

public record WeatherForecastResultDTO(
        String location,
        double latitude,
        double longitude,
        Instant retrievedAt,
        String source,
        List<WeatherForecastDTO> forecasts
) {
    public WeatherForecastResultDTO {
        forecasts = List.copyOf(forecasts);
    }
}
