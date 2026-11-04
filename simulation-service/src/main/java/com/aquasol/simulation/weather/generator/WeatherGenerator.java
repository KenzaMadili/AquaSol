package com.aquasol.simulation.weather.generator;

import com.aquasol.simulation.weather.model.WeatherData;
import com.aquasol.simulation.weather.model.WeatherScenario;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Generates weather values from a scenario so the values are correlated.
 * This is simulated project data, not a real weather forecast.
 */
@Component
public class WeatherGenerator {

    public WeatherData generate() {
        WeatherScenario scenario = chooseScenario();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        double temperature;
        int humidity;
        double precipitation;
        double windSpeed;

        switch (scenario) {
            case SUNNY -> {
                temperature = random.nextDouble(24.0, 36.0);
                humidity = random.nextInt(25, 56);
                precipitation = random.nextDouble(0.0, 0.3);
                windSpeed = random.nextDouble(2.0, 18.0);
            }
            case CLOUDY -> {
                temperature = random.nextDouble(16.0, 27.0);
                humidity = random.nextInt(50, 76);
                precipitation = random.nextDouble(0.0, 1.5);
                windSpeed = random.nextDouble(4.0, 22.0);
            }
            case RAINY -> {
                temperature = random.nextDouble(12.0, 23.0);
                humidity = random.nextInt(75, 96);
                precipitation = random.nextDouble(2.0, 18.0);
                windSpeed = random.nextDouble(8.0, 30.0);
            }
            case WINDY -> {
                temperature = random.nextDouble(14.0, 29.0);
                humidity = random.nextInt(30, 71);
                precipitation = random.nextDouble(0.0, 2.0);
                windSpeed = random.nextDouble(30.0, 65.0);
            }
            default -> throw new IllegalStateException("Unsupported weather scenario: " + scenario);
        }

        return new WeatherData(
                scenario,
                roundToOneDecimal(temperature),
                humidity,
                roundToOneDecimal(precipitation),
                roundToOneDecimal(windSpeed),
                Instant.now()
        );
    }

    private WeatherScenario chooseScenario() {
        int choice = ThreadLocalRandom.current().nextInt(100);
        if (choice < 40) return WeatherScenario.SUNNY;
        if (choice < 70) return WeatherScenario.CLOUDY;
        if (choice < 90) return WeatherScenario.RAINY;
        return WeatherScenario.WINDY;
    }

    private double roundToOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
