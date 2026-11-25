package com.aquasol.weather.dto;

import java.time.Instant;
import java.util.List;

public record WeatherForecastResponseDTO(Long farmId, String location, Instant retrievedAt, String source,
                                         Instant forecastHorizon, List<WeatherForecastDTO> forecastItems) {
    public WeatherForecastResponseDTO {
        forecastItems = List.copyOf(forecastItems);
    }
}
