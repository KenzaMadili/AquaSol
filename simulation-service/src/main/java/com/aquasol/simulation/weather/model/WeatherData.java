package com.aquasol.simulation.weather.model;

import java.time.Instant;

/**
 * Internal representation of one simulated weather observation.
 */
public record WeatherData(
        WeatherScenario scenario,
        double temperatureCelsius,
        int humidityPercent,
        double precipitationMm,
        double windSpeedKmh,
        Instant generatedAt
) {
}
