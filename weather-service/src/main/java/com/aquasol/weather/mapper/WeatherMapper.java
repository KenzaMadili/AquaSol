package com.aquasol.weather.mapper;

import com.aquasol.weather.dto.CurrentWeatherDTO;
import com.aquasol.weather.dto.WeatherForecastDTO;
import com.aquasol.weather.dto.WeatherForecastResultDTO;
import com.aquasol.weather.exception.WeatherProviderException;
import com.aquasol.weather.provider.WeatherApiResponseDTO;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class WeatherMapper {
    public CurrentWeatherDTO toCurrent(WeatherApiResponseDTO response, double requestedLatitude,
                                       double requestedLongitude, Instant retrievedAt) {
        if (response == null || response.location() == null || response.current() == null
                || response.current().condition() == null) {
            throw new WeatherProviderException("Weather provider returned an incomplete current-weather response");
        }
        var current = response.current();
        return new CurrentWeatherDTO(response.location().displayName(), requestedLatitude, requestedLongitude,
                current.tempC(), current.humidity(), current.windKph(), current.precipMm(),
                current.condition().text(), Instant.ofEpochSecond(current.lastUpdatedEpoch()), retrievedAt, "WeatherAPI.com");
    }

    public CurrentWeatherDTO toCurrent(WeatherApiResponseDTO response, Instant retrievedAt) {
        if (response == null || response.location() == null || response.current() == null
                || response.current().condition() == null) {
            throw new WeatherProviderException("Weather provider returned an incomplete current-weather response");
        }
        return toCurrent(response, response.location().lat(), response.location().lon(), retrievedAt);
    }

    public WeatherForecastResultDTO toForecast(WeatherApiResponseDTO response, double latitude,
                                               double longitude, Instant retrievedAt) {
        if (response == null || response.location() == null || response.forecast() == null
                || response.forecast().forecastday() == null) {
            throw new WeatherProviderException("Weather provider returned an incomplete forecast response");
        }
        List<WeatherForecastDTO> items = response.forecast().forecastday().stream()
                .filter(day -> day != null && day.hour() != null)
                .flatMap(day -> day.hour().stream())
                .filter(hour -> hour != null && hour.condition() != null)
                .map(hour -> new WeatherForecastDTO(Instant.ofEpochSecond(hour.timeEpoch()), hour.tempC(),
                        hour.chanceOfRain(), hour.precipMm(), hour.windKph(), hour.condition().text()))
                .toList();
        return new WeatherForecastResultDTO(response.location().displayName(), latitude, longitude,
                retrievedAt, "WeatherAPI.com", items);
    }

    public WeatherForecastResultDTO toForecast(WeatherApiResponseDTO response, Instant retrievedAt) {
        if (response == null || response.location() == null) {
            throw new WeatherProviderException("Weather provider returned an incomplete forecast response");
        }
        return toForecast(response, response.location().lat(), response.location().lon(), retrievedAt);
    }
}
