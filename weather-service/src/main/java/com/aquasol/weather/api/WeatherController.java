package com.aquasol.weather.api;

import com.aquasol.weather.dto.CurrentWeatherResponseDTO;
import com.aquasol.weather.dto.WeatherForecastDTO;
import com.aquasol.weather.dto.WeatherForecastResponseDTO;
import com.aquasol.weather.exception.WeatherProviderException;
import com.aquasol.weather.farm.FarmClient;
import com.aquasol.weather.farm.FarmResponseDTO;
import com.aquasol.weather.farm.FarmServiceException;
import com.aquasol.weather.service.WeatherService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/weather")
public class WeatherController {
    private final FarmClient farmClient;
    private final WeatherService weatherService;

    public WeatherController(FarmClient farmClient, WeatherService weatherService) {
        this.farmClient = farmClient;
        this.weatherService = weatherService;
    }

    @GetMapping("/current")
    @Operation(summary = "Get current weather for a farm", security = @SecurityRequirement(name = "bearerAuth"))
    public CurrentWeatherResponseDTO current(@RequestParam long farmId, HttpServletRequest request) {
        FarmResponseDTO farm = getFarm(farmId, request);
        requireLocation(farm);
        try {
            return CurrentWeatherResponseDTO.from(farm.id(), weatherService.getCurrentWeather(farm.location()));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Farm location is unavailable", exception);
        }
    }

    @GetMapping("/forecast")
    @Operation(summary = "Get forecast for a farm", security = @SecurityRequirement(name = "bearerAuth"))
    public WeatherForecastResponseDTO forecast(
            @RequestParam long farmId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            HttpServletRequest request) {
        FarmResponseDTO farm = getFarm(farmId, request);
        requireLocation(farm);
        var weather = weatherService.getForecast(farm.location());
        Instant start = from == null ? Instant.now() : from;
        Instant end = to == null ? weather.forecasts().stream().map(WeatherForecastDTO::forecastDateTime)
                .max(Instant::compareTo).orElse(start) : to;
        Instant maximum = weather.forecasts().stream().map(WeatherForecastDTO::forecastDateTime)
                .max(Instant::compareTo).orElse(start);
        if (end.isBefore(start) || end.isAfter(maximum)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Requested forecast range must be ordered and within the provider's available horizon");
        }
        List<WeatherForecastDTO> selected = weather.forecasts().stream()
                .filter(item -> !item.forecastDateTime().isBefore(start) && !item.forecastDateTime().isAfter(end))
                .toList();
        return new WeatherForecastResponseDTO(farm.id(), farm.location(), weather.retrievedAt(), weather.source(),
                maximum, selected);
    }

    private FarmResponseDTO getFarm(long farmId, HttpServletRequest request) {
        if (farmId <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "farmId must be positive");
        try {
            return farmClient.getFarm(farmId, request.getHeader("Authorization"));
        } catch (FarmServiceException exception) {
            if (exception.statusCode() == 404 || exception.statusCode() == 401 || exception.statusCode() == 403) {
                throw new ResponseStatusException(HttpStatus.valueOf(exception.statusCode()), "Farm is unavailable");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Farm Service is unavailable");
        }
    }

    private void requireLocation(FarmResponseDTO farm) {
        if (farm.location() == null || farm.location().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Farm location is unavailable");
        }
    }
}
