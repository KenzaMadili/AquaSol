package com.aquasol.weather.api;

import com.aquasol.weather.dto.CurrentWeatherDTO;
import com.aquasol.weather.dto.WeatherForecastDTO;
import com.aquasol.weather.dto.WeatherForecastResultDTO;
import com.aquasol.weather.alert.WeatherAlertPublisher;
import com.aquasol.weather.farm.FarmClient;
import com.aquasol.weather.farm.FarmResponseDTO;
import com.aquasol.weather.farm.FarmServiceException;
import com.aquasol.weather.security.JwtService;
import com.aquasol.weather.security.SecurityConfig;
import com.aquasol.weather.service.WeatherService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WeatherController.class)
@Import({SecurityConfig.class, JwtService.class, WeatherExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=" + WeatherControllerTest.SECRET)
class WeatherControllerTest {
    static final String SECRET = "weather-test-secret-weather-test-secret-123";
    private static final String AUTH = "Bearer " + Jwts.builder().subject("7").claim("role", "AGRICULTEUR")
            .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 3_600_000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes())).compact();

    @Autowired MockMvc mvc;
    @MockitoBean FarmClient farmClient;
    @MockitoBean WeatherService weatherService;
    @MockitoBean WeatherAlertPublisher alertPublisher;

    @Test
    void currentWeatherRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/weather/current").param("farmId", "5"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void currentWeatherUsesFarmLocationAndReturnsMappedData() throws Exception {
        when(farmClient.getFarm(5, AUTH)).thenReturn(new FarmResponseDTO(5L, "Farm", "Marrakech"));
        when(weatherService.getCurrentWeather("Marrakech")).thenReturn(new CurrentWeatherDTO("Marrakech, Morocco",
                31.63, -8.0, 25.0, 40, 12.0, 0.0, "Sunny", Instant.parse("2026-11-19T10:00:00Z"),
                Instant.parse("2026-11-19T10:02:00Z"), "WeatherAPI.com"));

        mvc.perform(get("/api/weather/current").param("farmId", "5").header("Authorization", AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmId").value(5))
                .andExpect(jsonPath("$.location").value("Marrakech, Morocco"))
                .andExpect(jsonPath("$.temperature").value(25.0))
                .andExpect(jsonPath("$.source").value("WeatherAPI.com"));
        verify(weatherService).getCurrentWeather("Marrakech");
    }

    @Test
    void forecastFiltersToRequestedRange() throws Exception {
        Instant first = Instant.parse("2026-11-19T11:00:00Z");
        Instant second = Instant.parse("2026-11-19T12:00:00Z");
        when(farmClient.getFarm(5, AUTH)).thenReturn(new FarmResponseDTO(5L, "Farm", "Marrakech"));
        when(weatherService.getForecast("Marrakech")).thenReturn(new WeatherForecastResultDTO("Marrakech, Morocco",
                31.63, -8.0, Instant.parse("2026-11-19T10:00:00Z"), "WeatherAPI.com", List.of(
                new WeatherForecastDTO(first, 24, 5, 0.0, 10.0, "Sunny"),
                new WeatherForecastDTO(second, 23, 25, 0.2, 8.0, "Light rain"))));

        mvc.perform(get("/api/weather/forecast").param("farmId", "5")
                        .param("from", "2026-11-19T11:30:00Z").param("to", "2026-11-19T12:00:00Z")
                        .header("Authorization", AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.forecastItems.length()").value(1))
                .andExpect(jsonPath("$.forecastItems[0].precipitationProbability").value(25));
    }

    @Test
    void rejectsUnavailableFarmLocation() throws Exception {
        when(farmClient.getFarm(5, AUTH)).thenReturn(new FarmResponseDTO(5L, "Farm", " "));
        mvc.perform(get("/api/weather/current").param("farmId", "5").header("Authorization", AUTH))
                .andExpect(status().isUnprocessableEntity());
        verifyNoInteractions(weatherService);
    }

    @Test
    void returnsNotFoundWhenFarmServiceDoesNotExposeTheFarm() throws Exception {
        when(farmClient.getFarm(99, AUTH)).thenThrow(new FarmServiceException("not found", 404));
        mvc.perform(get("/api/weather/current").param("farmId", "99").header("Authorization", AUTH))
                .andExpect(status().isNotFound());
    }
}
