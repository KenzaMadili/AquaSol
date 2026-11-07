
package com.aquasol.simulation.weather.generator;

import com.aquasol.simulation.weather.model.WeatherData;
import com.aquasol.simulation.weather.model.WeatherScenario;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Random;

@Component
public class WeatherGenerator {

    private final Clock clock;
    private final Random random;
    private WeatherData previousWeather;

    public WeatherGenerator(Clock clock, Random random) {
        this.clock = clock;
        this.random = random;
    }

    public synchronized WeatherData generate() {
        if (previousWeather == null) {
            previousWeather = generateInitialWeather(random);
            return previousWeather;
        }

        WeatherScenario scenario =
                chooseNextScenario(previousWeather.scenario(), random);

        double temperature = adjustValue(
                previousWeather.temperatureCelsius(), 1.0, random);

        int humidity = (int) Math.round(adjustValue(
                previousWeather.humidityPercent(), 3.0, random));

        double windSpeed = adjustValue(
                previousWeather.windSpeedKmh(), 2.0, random);

        double precipitation = generatePrecipitation(
                scenario, previousWeather.precipitationMm(), random);

        // Keep values within the selected scenario's ranges.
        temperature = clamp(temperature,
                minTemperature(scenario), maxTemperature(scenario));

        humidity = (int) clamp(
                humidity,
                minHumidity(scenario),
                maxHumidity(scenario)
        );

        windSpeed = clamp(windSpeed,
                minWind(scenario), maxWind(scenario));

        previousWeather = new WeatherData(
                scenario,
                roundToOneDecimal(temperature),
                (int) humidity,
                roundToOneDecimal(precipitation),
                roundToOneDecimal(windSpeed),
                clock.instant()
        );

        return previousWeather;
    }

    private WeatherData generateInitialWeather(Random random) {
        WeatherScenario scenario = chooseInitialScenario(random);

        double temperature = random.nextDouble(
                minTemperature(scenario), maxTemperature(scenario));

        int humidity = random.nextInt(
                minHumidity(scenario), maxHumidity(scenario) + 1);

        double precipitation = generatePrecipitation(scenario, 0.0, random);

        double windSpeed = random.nextDouble(
                minWind(scenario), maxWind(scenario));

        return new WeatherData(
                scenario,
                roundToOneDecimal(temperature),
                humidity,
                roundToOneDecimal(precipitation),
                roundToOneDecimal(windSpeed),
                clock.instant()
        );
    }

    private WeatherScenario chooseInitialScenario(Random random) {
        int choice = random.nextInt(100);

        if (choice < 40) return WeatherScenario.SUNNY;
        if (choice < 70) return WeatherScenario.CLOUDY;
        if (choice < 90) return WeatherScenario.RAINY;
        return WeatherScenario.WINDY;
    }

    private WeatherScenario chooseNextScenario(
            WeatherScenario current, Random random) {

        int choice = random.nextInt(100);

        // Usually retain the current scenario.
        if (choice < 85) {
            return current;
        }

        return switch (current) {
            case SUNNY -> choice < 95
                    ? WeatherScenario.CLOUDY : WeatherScenario.WINDY;

            case CLOUDY -> choice < 93
                    ? WeatherScenario.SUNNY : WeatherScenario.RAINY;

            case RAINY -> choice < 95
                    ? WeatherScenario.CLOUDY : WeatherScenario.WINDY;

            case WINDY -> choice < 95
                    ? WeatherScenario.CLOUDY : WeatherScenario.SUNNY;
        };
    }

    private double generatePrecipitation(
            WeatherScenario scenario,
            double previous,
            Random random) {

        return switch (scenario) {
            case SUNNY -> random.nextDouble(0.0, 0.3);
            case CLOUDY -> random.nextDouble(0.0, 1.0);
            case RAINY -> clamp(
                    previous + random.nextDouble(-0.5, 1.5), 0.0, 18.0);
            case WINDY -> random.nextDouble(0.0, 1.0);
        };
    }

    private double adjustValue(
            double previous, double maxChange, Random random) {

        return previous + (random.nextDouble() * 2.0 - 1.0) * maxChange;
    }

    private double minTemperature(WeatherScenario s) {
        return switch (s) {
            case SUNNY -> 24;
            case CLOUDY -> 16;
            case RAINY -> 12;
            case WINDY -> 14;
        };
    }

    private double maxTemperature(WeatherScenario s) {
        return switch (s) {
            case SUNNY -> 36;
            case CLOUDY -> 27;
            case RAINY -> 23;
            case WINDY -> 29;
        };
    }

    private int minHumidity(WeatherScenario s) {
        return switch (s) {
            case SUNNY -> 25;
            case CLOUDY -> 50;
            case RAINY -> 75;
            case WINDY -> 30;
        };
    }

    private int maxHumidity(WeatherScenario s) {
        return switch (s) {
            case SUNNY -> 55;
            case CLOUDY -> 75;
            case RAINY -> 95;
            case WINDY -> 70;
        };
    }

    private double minWind(WeatherScenario s) {
        return switch (s) {
            case SUNNY -> 2;
            case CLOUDY -> 4;
            case RAINY -> 8;
            case WINDY -> 30;
        };
    }

    private double maxWind(WeatherScenario s) {
        return switch (s) {
            case SUNNY -> 18;
            case CLOUDY -> 22;
            case RAINY -> 30;
            case WINDY -> 65;
        };
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(value, max));
    }

    private double roundToOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
