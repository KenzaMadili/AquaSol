package com.aquasol.weather.service;

import com.aquasol.weather.config.WeatherProviderProperties;
import com.aquasol.weather.dto.CurrentWeatherDTO;
import com.aquasol.weather.dto.WeatherCacheMetadataDTO;
import com.aquasol.weather.dto.WeatherForecastResultDTO;
import com.aquasol.weather.exception.WeatherProviderException;
import com.aquasol.weather.mapper.WeatherMapper;
import com.aquasol.weather.provider.WeatherProviderClient;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Internal reusable integration API for AQUA-25/26 and other backend services. */
@Service
public class WeatherService {
    private final WeatherProviderClient client;
    private final WeatherMapper mapper;
    private final Clock clock;
    private final CacheManager cacheManager;
    private final Duration currentCacheTtl;
    private final Duration forecastCacheTtl;
    private final com.github.benmanes.caffeine.cache.Cache<String, Instant> previousExpiries =
            Caffeine.newBuilder().maximumSize(10_000).expireAfterWrite(7, TimeUnit.DAYS).build();

    @Autowired
    public WeatherService(WeatherProviderClient client, WeatherMapper mapper,
                          CacheManager cacheManager, WeatherProviderProperties properties) {
        this(client, mapper, Clock.systemUTC(), cacheManager, properties.currentCacheTtl(),
                properties.forecastCacheTtl());
    }

    /** Compatibility constructor for direct callers that don't use Spring caching. */
    public WeatherService(WeatherProviderClient client, WeatherMapper mapper) {
        this(client, mapper, Clock.systemUTC(), new org.springframework.cache.concurrent.ConcurrentMapCacheManager(
                "currentWeather", "weatherForecast"), Duration.ofMinutes(10), Duration.ofMinutes(60));
    }

    WeatherService(WeatherProviderClient client, WeatherMapper mapper, Clock clock) {
        this(client, mapper, clock, new org.springframework.cache.concurrent.ConcurrentMapCacheManager(
                "currentWeather", "weatherForecast"), Duration.ofMinutes(10), Duration.ofMinutes(60));
    }

    WeatherService(WeatherProviderClient client, WeatherMapper mapper, Clock clock,
                   CacheManager cacheManager, Duration currentCacheTtl, Duration forecastCacheTtl) {
        this.client = client;
        this.mapper = mapper;
        this.clock = clock;
        this.cacheManager = cacheManager;
        this.currentCacheTtl = currentCacheTtl;
        this.forecastCacheTtl = forecastCacheTtl;
    }

    public CurrentWeatherDTO getCurrentWeather(double latitude, double longitude) {
        return getCurrentWeatherWithCache(latitude, longitude).data();
    }

    public CurrentWeatherDTO getCurrentWeather(String location) {
        return getCurrentWeatherWithCache(location).data();
    }

    public WeatherCacheResult<CurrentWeatherDTO> getCurrentWeatherWithCache(double latitude, double longitude) {
        validateCoordinates(latitude, longitude);
        String key = latitude + ":" + longitude;
        return cached("currentWeather", key, currentCacheTtl,
                () -> mapper.toCurrent(client.getCurrent(latitude, longitude), latitude, longitude, Instant.now(clock)));
    }

    public WeatherCacheResult<CurrentWeatherDTO> getCurrentWeatherWithCache(String location) {
        validateLocation(location);
        String normalized = location.trim();
        String key = "location:" + normalized.toLowerCase(java.util.Locale.ROOT);
        return cached("currentWeather", key, currentCacheTtl,
                () -> mapper.toCurrent(client.getCurrent(normalized), Instant.now(clock)));
    }

    public WeatherForecastResultDTO getForecast(double latitude, double longitude) {
        return getForecastWithCache(latitude, longitude).data();
    }

    public WeatherForecastResultDTO getForecast(String location) {
        return getForecastWithCache(location).data();
    }

    public WeatherCacheResult<WeatherForecastResultDTO> getForecastWithCache(double latitude, double longitude) {
        validateCoordinates(latitude, longitude);
        String key = latitude + ":" + longitude;
        return cached("weatherForecast", key, forecastCacheTtl,
                () -> mapper.toForecast(client.getForecast(latitude, longitude), latitude, longitude, Instant.now(clock)));
    }

    public WeatherCacheResult<WeatherForecastResultDTO> getForecastWithCache(String location) {
        validateLocation(location);
        String normalized = location.trim();
        String key = "location:" + normalized.toLowerCase(java.util.Locale.ROOT);
        return cached("weatherForecast", key, forecastCacheTtl,
                () -> mapper.toForecast(client.getForecast(normalized), Instant.now(clock)));
    }

    private <T> WeatherCacheResult<T> cached(String cacheName, String key, Duration ttl, Supplier<T> loader) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) throw new IllegalStateException("Weather cache is not configured: " + cacheName);

        Instant now = Instant.now(clock);
        String expiryKey = cacheName + ":" + key;
        Cache.ValueWrapper wrapper = cache.get(key);
        if (wrapper != null && wrapper.get() instanceof CacheEntry<?> entry) {
            if (entry.expiresAt().isAfter(now)) {
                return result((T) entry.data(), "HIT", entry.retrievedAt(), entry.expiresAt(), ttl);
            }
            cache.evict(key);
        }

        Instant previousExpiry = previousExpiries.getIfPresent(expiryKey);
        boolean expired = previousExpiry != null && !previousExpiry.isAfter(now);
        T data = loader.get();
        Instant retrievedAt = retrievedAt(data);
        Instant expiresAt = retrievedAt.plus(ttl);
        cache.put(key, new CacheEntry<>(data, retrievedAt, expiresAt));
        previousExpiries.put(expiryKey, expiresAt);
        return result(data, expired ? "REFRESHED_AFTER_EXPIRY" : "MISS", retrievedAt, expiresAt, ttl);
    }

    private Instant retrievedAt(Object data) {
        if (data instanceof CurrentWeatherDTO current) return current.retrievedAt();
        if (data instanceof WeatherForecastResultDTO forecast) return forecast.retrievedAt();
        throw new WeatherProviderException("Weather cache received an unsupported response type");
    }

    private <T> WeatherCacheResult<T> result(T data, String status, Instant retrievedAt,
                                              Instant expiresAt, Duration ttl) {
        return new WeatherCacheResult<>(data,
                new WeatherCacheMetadataDTO(status, retrievedAt, expiresAt, ttl.toSeconds()));
    }

    private record CacheEntry<T>(T data, Instant retrievedAt, Instant expiresAt) {
    }

    private void validateLocation(String location) {
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Farm location is missing");
        }
    }

    private void validateCoordinates(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Coordinates must be finite and within latitude/longitude bounds");
        }
    }
}
