package com.aquasol.weather.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.net.URI;
import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "weather.provider")
public record WeatherProviderProperties(
        URI baseUrl,
        @NotBlank String apiKey,
        Duration connectTimeout,
        Duration readTimeout,
        Duration currentCacheTtl,
        Duration forecastCacheTtl,
        @Min(1) @Max(3) int forecastDays,
        @Min(1) int maxCallsPerDay
) {
}
