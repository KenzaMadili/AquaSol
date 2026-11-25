package com.aquasol.weather.mapper;

import com.aquasol.weather.exception.WeatherProviderException;
import com.aquasol.weather.provider.WeatherApiResponseDTO;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WeatherMapperTest {
    private final WeatherMapper mapper = new WeatherMapper();

    @Test
    void mapsCurrentWeatherAndKeepsOptionalFieldsAbsent() {
        var response = new WeatherApiResponseDTO(
                new WeatherApiResponseDTO.Location("Marrakech", null, "Morocco", 31.63, -8.0, "Africa/Casablanca"),
                new WeatherApiResponseDTO.Current(1_700_000_000L, 25.5, null, null, null,
                        new WeatherApiResponseDTO.Condition("Sunny")), null);

        var result = mapper.toCurrent(response, 31.63, -8.0, Instant.parse("2026-11-19T10:00:00Z"));

        assertEquals("Marrakech, Morocco", result.location());
        assertEquals(25.5, result.temperature());
        assertNull(result.humidity());
        assertNull(result.windSpeed());
        assertNull(result.precipitation());
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), result.observedAt());
        assertEquals("WeatherAPI.com", result.source());
    }

    @Test
    void mapsHourlyForecastIncludingOptionalRainChance() {
        var response = new WeatherApiResponseDTO(
                new WeatherApiResponseDTO.Location("Marrakech", "Marrakech-Safi", "Morocco", 31.63, -8.0, "Africa/Casablanca"),
                null,
                new WeatherApiResponseDTO.Forecast(List.of(new WeatherApiResponseDTO.ForecastDay(List.of(
                        new WeatherApiResponseDTO.Hour(1_700_000_000L, 22.0, 40, 1.2, 14.0,
                                new WeatherApiResponseDTO.Condition("Light rain")))))));

        var result = mapper.toForecast(response, 31.63, -8.0, Instant.parse("2026-11-19T10:00:00Z"));

        assertEquals(1, result.forecasts().size());
        assertEquals(40, result.forecasts().get(0).precipitationProbability());
        assertEquals(1.2, result.forecasts().get(0).precipitationAmount());
    }

    @Test
    void rejectsIncompleteProviderResponse() {
        assertThrows(WeatherProviderException.class,
                () -> mapper.toCurrent(null, 0, 0, Instant.now()));
    }
}
