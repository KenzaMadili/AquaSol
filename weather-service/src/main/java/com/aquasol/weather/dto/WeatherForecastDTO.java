package com.aquasol.weather.dto;

import java.time.Instant;

public record WeatherForecastDTO(
        Instant forecastDateTime,
        double temperature,
        Integer precipitationProbability,
        Double precipitationAmount,
        Double windSpeed,
        String weatherCondition
) {
}
