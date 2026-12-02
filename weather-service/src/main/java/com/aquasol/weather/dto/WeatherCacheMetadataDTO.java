package com.aquasol.weather.dto;

import java.time.Instant;

/** Describes the cache entry used to serve a weather response. */
public record WeatherCacheMetadataDTO(
        String status,
        Instant retrievedAt,
        Instant expiresAt,
        long ttlSeconds) {
}
