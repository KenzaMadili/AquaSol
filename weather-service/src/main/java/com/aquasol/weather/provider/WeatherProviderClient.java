package com.aquasol.weather.provider;

import com.aquasol.weather.config.WeatherProviderProperties;
import com.aquasol.weather.exception.WeatherProviderException;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class WeatherProviderClient {
    private final RestClient restClient;
    private final WeatherProviderProperties properties;
    private final WeatherCallRateLimiter rateLimiter;

    public WeatherProviderClient(RestClient weatherRestClient, WeatherProviderProperties properties,
                                 WeatherCallRateLimiter rateLimiter) {
        this.restClient = weatherRestClient;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
    }

    public WeatherApiResponseDTO getCurrent(double latitude, double longitude) {
        return get("/current.json", latitude, longitude, null);
    }

    public WeatherApiResponseDTO getCurrent(String location) {
        return get("/current.json", location, null);
    }

    public WeatherApiResponseDTO getForecast(double latitude, double longitude) {
        return get("/forecast.json", latitude, longitude, properties.forecastDays());
    }

    public WeatherApiResponseDTO getForecast(String location) {
        return get("/forecast.json", location, properties.forecastDays());
    }

    private WeatherApiResponseDTO get(String path, String location, Integer days) {
        rateLimiter.reserveCall();
        try {
            return restClient.get().uri(uriBuilder -> {
                var builder = uriBuilder.path(path).queryParam("key", properties.apiKey())
                        .queryParam("q", location);
                if (days != null) builder.queryParam("days", days);
                return builder.build();
            }).retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new WeatherProviderException("Weather provider returned HTTP " + response.getStatusCode().value());
                    })
                    .body(WeatherApiResponseDTO.class);
        } catch (WeatherProviderException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new WeatherProviderException("Weather provider request failed", ex);
        }
    }

    private WeatherApiResponseDTO get(String path, double latitude, double longitude, Integer days) {
        rateLimiter.reserveCall();
        try {
            return restClient.get().uri(uriBuilder -> {
                var builder = uriBuilder.path(path).queryParam("key", properties.apiKey())
                        .queryParam("q", latitude + "," + longitude);
                if (days != null) builder.queryParam("days", days);
                return builder.build();
            }).retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new WeatherProviderException("Weather provider returned HTTP " + response.getStatusCode().value());
                    })
                    .body(WeatherApiResponseDTO.class);
        } catch (WeatherProviderException ex) {
            throw ex;
        } catch (RestClientException ex) {
            // Do not include request URI or provider exception text: the key is a query parameter.
            throw new WeatherProviderException("Weather provider request failed", ex);
        }
    }
}
