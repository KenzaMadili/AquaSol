package com.aquasol.weather.service;

import com.aquasol.weather.dto.WeatherCacheMetadataDTO;

/** Weather payload plus cache freshness metadata for API responses. */
public record WeatherCacheResult<T>(T data, WeatherCacheMetadataDTO cache) {
}
