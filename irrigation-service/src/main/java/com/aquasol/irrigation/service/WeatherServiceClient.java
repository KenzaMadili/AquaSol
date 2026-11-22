
package com.aquasol.irrigation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Component
public class WeatherServiceClient {

    private static final Logger log =
            LoggerFactory.getLogger(WeatherServiceClient.class);

    private final RestClient restClient;

    public WeatherServiceClient(
            RestClient.Builder builder,
            @Value("${services.weather.base-url:http://localhost:8085}")
            String weatherServiceUrl) {

        this.restClient = builder
                .baseUrl(weatherServiceUrl)
                .build();

        log.info("Weather Service URL configured: {}", weatherServiceUrl);
    }

    public CurrentWeatherInfo getCurrentWeather(
            Long farmId,
            String authorizationHeader) {

        log.info("Retrieving current weather for farmId={}", farmId);

        try {
            return restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/weather/current")
                            .queryParam("farmId", farmId)
                            .build())
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(CurrentWeatherInfo.class);

        } catch (RestClientResponseException exception) {

            log.error(
                    "Weather Service returned HTTP status: {}",
                    exception.getStatusCode()
            );

            throw new ResponseStatusException(
                    exception.getStatusCode(),
                    "Unable to retrieve current weather information."
            );
        }
    }

    public Optional<WeatherForecastInfo> getForecast(Long farmId, String authorizationHeader) {
        try {
            WeatherForecastInfo forecast = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/weather/forecast")
                            .queryParam("farmId", farmId).build())
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(WeatherForecastInfo.class);
            return Optional.ofNullable(forecast);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 401 || exception.getStatusCode().value() == 403) {
                throw new ResponseStatusException(exception.getStatusCode(), "Weather Service denied access.");
            }
            log.warn("Weather forecast unavailable (HTTP {}).", exception.getStatusCode());
            return Optional.empty();
        } catch (ResourceAccessException exception) {
            log.warn("Weather forecast service is unreachable.");
            return Optional.empty();
        }
    }

    public record CurrentWeatherInfo(
            Long farmId,
            String location,
            double latitude,
            double longitude,
            double temperature,
            Integer humidity,
            Double windSpeed,
            Double precipitation,
            String weatherCondition,
            Instant observedAt,
            Instant retrievedAt,
            String source
    ) {}

    public record WeatherForecastInfo(
            Long farmId,
            String location,
            Instant retrievedAt,
            String source,
            Instant forecastHorizon,
            List<ForecastItem> forecastItems) {
        public WeatherForecastInfo {
            forecastItems = forecastItems == null ? List.of() : List.copyOf(forecastItems);
        }
    }

    public record ForecastItem(
            Instant forecastDateTime,
            double temperature,
            Integer precipitationProbability,
            Double precipitationAmount,
            Double windSpeed,
            String weatherCondition) {
        public BigDecimal precipitationAmountAsBigDecimal() {
            return precipitationAmount == null || !Double.isFinite(precipitationAmount)
                    || precipitationAmount < 0 ? null : BigDecimal.valueOf(precipitationAmount);
        }
    }
}
