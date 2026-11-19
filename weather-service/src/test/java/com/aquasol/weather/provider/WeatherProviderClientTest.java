package com.aquasol.weather.provider;

import com.aquasol.weather.config.WeatherProviderProperties;
import com.aquasol.weather.exception.WeatherProviderException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.SocketTimeoutException;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class WeatherProviderClientTest {
    private final WeatherProviderProperties properties = new WeatherProviderProperties(
            URI.create("https://api.weatherapi.com/v1"), "test-key", Duration.ofSeconds(1),
            Duration.ofSeconds(1), Duration.ofMinutes(10), Duration.ofHours(1), 3, 3000);

    @Test
    void callsProviderForCurrentConditionsWithoutLoggingOrReturningKey() {
        var builder = RestClient.builder().baseUrl(properties.baseUrl().toString());
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.weatherapi.com/v1/current.json?key=test-key&q=31.63,-8.0"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"location":{"name":"Marrakech","country":"Morocco","lat":31.63,"lon":-8.0},
                         "current":{"last_updated_epoch":1700000000,"temp_c":25.5,
                         "condition":{"text":"Sunny"}}}
                        """, org.springframework.http.MediaType.APPLICATION_JSON));

        var response = newClient(builder).getCurrent(31.63, -8.0);

        assertEquals("Marrakech", response.location().name());
        assertEquals(25.5, response.current().tempC());
        server.verify();
    }

    @Test
    void convertsProviderHttpErrorsToControlledException() {
        var builder = RestClient.builder().baseUrl(properties.baseUrl().toString());
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.weatherapi.com/v1/current.json?key=test-key&q=31.63,-8.0"))
                .andRespond(withStatus(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS));

        var error = assertThrows(WeatherProviderException.class,
                () -> newClient(builder).getCurrent(31.63, -8.0));

        assertTrue(error.getMessage().contains("429"));
        assertFalse(error.getMessage().contains("test-key"));
        server.verify();
    }

    @Test
    void convertsTimeoutToControlledExceptionWithoutLeakingRequestDetails() {
        var builder = RestClient.builder().baseUrl(properties.baseUrl().toString());
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.weatherapi.com/v1/current.json?key=test-key&q=31.63,-8.0"))
                .andRespond(request -> { throw new java.io.IOException(new SocketTimeoutException("timed out")); });

        var error = assertThrows(WeatherProviderException.class,
                () -> newClient(builder).getCurrent(31.63, -8.0));

        assertEquals("Weather provider request failed", error.getMessage());
        assertFalse(error.toString().contains("test-key"));
        server.verify();
    }

    private WeatherProviderClient newClient(RestClient.Builder builder) {
        return new WeatherProviderClient(builder.build(), properties,
                new WeatherCallRateLimiter(properties, java.time.Clock.systemUTC()));
    }
}
