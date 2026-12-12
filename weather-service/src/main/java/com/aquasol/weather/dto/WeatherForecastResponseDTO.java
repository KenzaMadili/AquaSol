package com.aquasol.weather.dto;

import java.time.Instant;
import java.util.List;

public record WeatherForecastResponseDTO(Long farmId, String location, Instant retrievedAt, String source,
                                         Instant forecastHorizon, List<WeatherForecastDTO> forecastItems,
                                         WeatherCacheMetadataDTO cache) {
    public WeatherForecastResponseDTO {
        forecastItems = List.copyOf(forecastItems);
    }

    public WeatherForecastResponseDTO(Long farmId, String location, Instant retrievedAt, String source,
                                      Instant forecastHorizon, List<WeatherForecastDTO> forecastItems) {
        this(farmId, location, retrievedAt, source, forecastHorizon, forecastItems, null);
    }
}
