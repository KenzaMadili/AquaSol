
package com.aquasol.simulation.weather.generator;

import com.aquasol.simulation.weather.model.WeatherData;
import com.aquasol.simulation.weather.model.WeatherScenario;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class WeatherGeneratorTest {

    private final WeatherGenerator generator = new WeatherGenerator(Clock.systemUTC(), new Random(42));

    @Test
    void shouldGenerateValuesWithinExpectedRanges() {

        for (int i = 0; i < 500; i++) {
            WeatherData data = generator.generate();

            assertNotNull(data.scenario());
            assertNotNull(data.generatedAt());

            assertTrue(data.humidityPercent() >= 25
                    && data.humidityPercent() <= 95);

            assertTrue(data.temperatureCelsius() >= 12.0
                    && data.temperatureCelsius() <= 36.0);

            assertTrue(data.precipitationMm() >= 0.0
                    && data.precipitationMm() <= 18.0);

            assertTrue(data.windSpeedKmh() >= 2.0
                    && data.windSpeedKmh() <= 65.0);
        }
    }

    @Test
    void shouldRespectScenarioConstraints() {

        for (int i = 0; i < 500; i++) {
            WeatherData data = generator.generate();

            if (data.scenario() == WeatherScenario.RAINY) {
                assertTrue(data.humidityPercent() >= 75);
                assertTrue(data.temperatureCelsius() <= 23.0);
            }

            if (data.scenario() == WeatherScenario.WINDY) {
                assertTrue(data.windSpeedKmh() >= 30.0);
            }

            if (data.scenario() == WeatherScenario.SUNNY) {
                assertTrue(data.precipitationMm() <= 0.3);
            }
        }
    }

    @Test
    void shouldLimitTemperatureChangesBetweenGenerations() {

        WeatherData previous = generator.generate();

        for (int i = 0; i < 100; i++) {
            WeatherData current = generator.generate();

            if (current.scenario() == previous.scenario()) {
                double difference = Math.abs(
                        current.temperatureCelsius()
                                - previous.temperatureCelsius()
                );

                assertTrue(difference <= 1.0,
                        "Temperature changed too much: " + difference);
            }

            previous = current;
        }
    }
}
