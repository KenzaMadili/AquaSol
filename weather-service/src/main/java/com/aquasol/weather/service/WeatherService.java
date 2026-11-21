package com.aquasol.weather.service;

import com.aquasol.weather.dto.CurrentWeatherDTO;
import com.aquasol.weather.dto.WeatherForecastResultDTO;
import com.aquasol.weather.exception.WeatherProviderException;
import com.aquasol.weather.mapper.WeatherMapper;
import com.aquasol.weather.provider.WeatherProviderClient;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/** Internal reusable integration API for AQUA-25/26 and other backend services. */
@Service
public class WeatherService {
    private final WeatherProviderClient client;
    private final WeatherMapper mapper;
    private final Clock clock;

    @Autowired
    public WeatherService(WeatherProviderClient client, WeatherMapper mapper) {
        this(client, mapper, Clock.systemUTC());
    }

    WeatherService(WeatherProviderClient client, WeatherMapper mapper, Clock clock) {
        this.client = client;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Cacheable(cacheNames = "currentWeather", key = "#latitude + ':' + #longitude")
    public CurrentWeatherDTO getCurrentWeather(double latitude, double longitude) {
        validateCoordinates(latitude, longitude);
        var response = client.getCurrent(latitude, longitude);
        return mapper.toCurrent(response, latitude, longitude, Instant.now(clock));
    }

    @Cacheable(cacheNames = "currentWeather", key = "'location:' + (#location == null ? '' : #location.trim().toLowerCase())")
    public CurrentWeatherDTO getCurrentWeather(String location) {
        validateLocation(location);
        return mapper.toCurrent(client.getCurrent(location.trim()), Instant.now(clock));
    }

    @Cacheable(cacheNames = "weatherForecast", key = "#latitude + ':' + #longitude")
    public WeatherForecastResultDTO getForecast(double latitude, double longitude) {
        validateCoordinates(latitude, longitude);
        var response = client.getForecast(latitude, longitude);
        return mapper.toForecast(response, latitude, longitude, Instant.now(clock));
    }

    @Cacheable(cacheNames = "weatherForecast", key = "'location:' + (#location == null ? '' : #location.trim().toLowerCase())")
    public WeatherForecastResultDTO getForecast(String location) {
        validateLocation(location);
        return mapper.toForecast(client.getForecast(location.trim()), Instant.now(clock));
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
