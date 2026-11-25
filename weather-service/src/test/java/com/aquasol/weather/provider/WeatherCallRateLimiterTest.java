package com.aquasol.weather.provider;

import com.aquasol.weather.config.WeatherProviderProperties;
import com.aquasol.weather.exception.WeatherRateLimitException;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertThrows;

class WeatherCallRateLimiterTest {
    @Test
    void blocksCallsPastDailyBudget() {
        var properties = new WeatherProviderProperties(URI.create("https://api.weatherapi.com/v1"), "test-key",
                Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofMinutes(10), Duration.ofHours(1), 3, 1);
        var clock = Clock.fixed(Instant.parse("2026-11-19T23:59:59Z"), ZoneOffset.UTC);
        var limiter = new WeatherCallRateLimiter(properties, clock);

        limiter.reserveCall();
        assertThrows(WeatherRateLimitException.class, limiter::reserveCall);
    }
}
