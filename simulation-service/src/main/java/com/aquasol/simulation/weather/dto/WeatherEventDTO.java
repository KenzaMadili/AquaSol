package com.aquasol.simulation.weather.dto;

import com.aquasol.simulation.weather.model.WeatherScenario;

import java.time.Instant;

/**
 * Event contract sent to the Weather Service through RabbitMQ.
 * Keep this payload stable and coordinate changes with the Weather Service team.
 */
public record WeatherEventDTO(
        WeatherScenario scenario,
        double temperatureCelsius,
        int humidityPercent,
        double precipitationMm,
        double windSpeedKmh,
        Instant generatedAt
) {
}
