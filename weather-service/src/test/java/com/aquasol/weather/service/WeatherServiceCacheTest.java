package com.aquasol.weather.service;

import com.aquasol.weather.dto.CurrentWeatherDTO;
import com.aquasol.weather.provider.WeatherProviderClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.cache.CacheManager;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {"weather.provider.api-key=test-key",
        "jwt.secret=weather-test-secret-weather-test-secret-123"})
class WeatherServiceCacheTest {
    @Autowired WeatherService weatherService;
    @Autowired CacheManager cacheManager;
    @MockitoBean WeatherProviderClient client;

    @BeforeEach
    void clearCache() {
        cacheManager.getCache("currentWeather").clear();
        cacheManager.getCache("weatherForecast").clear();
        reset(client);
    }

    @Test
    void reusesCachedCurrentWeatherForSameCoordinates() {
        var response = new com.aquasol.weather.provider.WeatherApiResponseDTO(
                new com.aquasol.weather.provider.WeatherApiResponseDTO.Location(
                        "Marrakech", null, "Morocco", 31.63, -8.0, "Africa/Casablanca"),
                new com.aquasol.weather.provider.WeatherApiResponseDTO.Current(1_700_000_000L, 25.5,
                        30, 10.0, 0.0, new com.aquasol.weather.provider.WeatherApiResponseDTO.Condition("Sunny")), null);
        when(client.getCurrent(31.63, -8.0)).thenReturn(response);

        CurrentWeatherDTO first = weatherService.getCurrentWeather(31.63, -8.0);
        CurrentWeatherDTO second = weatherService.getCurrentWeather(31.63, -8.0);

        assertSame(first, second);
        assertEquals("WeatherAPI.com", second.source());
        assertTrue(second.retrievedAt().isAfter(Instant.EPOCH));
        verify(client, times(1)).getCurrent(31.63, -8.0);
    }

    @Test
    void rejectsInvalidCoordinatesBeforeCallingProvider() {
        assertThrows(IllegalArgumentException.class, () -> weatherService.getCurrentWeather(91, -8));
        verifyNoInteractions(client);
    }
}
