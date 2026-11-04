package com.aquasol.simulation.weather.generator;

import com.aquasol.simulation.weather.model.WeatherData;
import com.aquasol.simulation.weather.model.WeatherScenario;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WeatherGeneratorTest {

    private final WeatherGenerator generator = new WeatherGenerator();

    @Test
    void shouldGenerateValuesWithinExpectedRanges() {
        for (int i = 0; i < 500; i++) {
            WeatherData data = generator.generate();

            assertNotNull(data.scenario());
            assertNotNull(data.generatedAt());
            assertTrue(data.humidityPercent() >= 25 && data.humidityPercent() <= 95);
            assertTrue(data.temperatureCelsius() >= 12.0 && data.temperatureCelsius() <= 36.0);
            assertTrue(data.precipitationMm() >= 0.0 && data.precipitationMm() <= 18.0);
            assertTrue(data.windSpeedKmh() >= 2.0 && data.windSpeedKmh() <= 65.0);

            if (data.scenario() == WeatherScenario.RAINY) {
                assertTrue(data.precipitationMm() >= 2.0);
                assertTrue(data.humidityPercent() >= 75);
            }
            if (data.scenario() == WeatherScenario.WINDY) {
                assertTrue(data.windSpeedKmh() >= 30.0);
            }
        }
    }
}
