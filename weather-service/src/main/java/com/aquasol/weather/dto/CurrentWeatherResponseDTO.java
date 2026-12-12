package com.aquasol.weather.dto;

import java.time.Instant;

public record CurrentWeatherResponseDTO(Long farmId, String location, double latitude, double longitude,
                                        double temperature, Integer humidity, Double windSpeed,
                                        Double precipitation, String weatherCondition, Instant observedAt,
                                        Instant retrievedAt, String source, WeatherCacheMetadataDTO cache) {
    public static CurrentWeatherResponseDTO from(Long farmId, CurrentWeatherDTO weather) {
        return from(farmId, weather, null);
    }

    public static CurrentWeatherResponseDTO from(Long farmId, CurrentWeatherDTO weather,
                                                 WeatherCacheMetadataDTO cache) {
        return new CurrentWeatherResponseDTO(farmId, weather.location(), weather.latitude(), weather.longitude(),
                weather.temperature(), weather.humidity(), weather.windSpeed(), weather.precipitation(),
                weather.weatherCondition(), weather.observedAt(), weather.retrievedAt(), weather.source(), cache);
    }
}
