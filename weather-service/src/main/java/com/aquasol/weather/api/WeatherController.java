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
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

@RestController
@RequestMapping("/api/weather")
public class WeatherController {
    private final FarmClient farmClient;
    private final WeatherService weatherService;
    private com.aquasol.weather.alert.WeatherAlertPublisher alertPublisher;
    @Value("${weather.alerts.heat-celsius:40}") private double heatThresholdC = 40;
    @Value("${weather.alerts.frost-celsius:0}") private double frostThresholdC = 0;
    @Value("${weather.alerts.heavy-rain-mm:20}") private double heavyRainThresholdMm = 20;
    @Value("${weather.alerts.strong-wind-kph:50}") private double strongWindThresholdKph = 50;
    @Value("${weather.alerts.drought-daily-rain-mm:1}") private double droughtDailyRainMm = 1;
    @Value("${weather.alerts.drought-days:3}") private int droughtDays = 3;

    public WeatherController(FarmClient farmClient, WeatherService weatherService) {
        this.farmClient = farmClient;
        this.weatherService = weatherService;
    }

    @Autowired
    public void setAlertPublisher(com.aquasol.weather.alert.WeatherAlertPublisher publisher) {
        this.alertPublisher = publisher;
    }

    @GetMapping("/current")
    @Operation(summary = "Get current weather for a farm", security = @SecurityRequirement(name = "bearerAuth"))
    public CurrentWeatherResponseDTO current(@RequestParam long farmId, HttpServletRequest request) {
        FarmResponseDTO farm = getFarm(farmId, request);
        requireLocation(farm);
        try {
            var result = weatherService.getCurrentWeatherWithCache(farm.location());
            var current = result == null ? weatherService.getCurrentWeather(farm.location()) : result.data();
            publishCurrentAlerts(farm.id(), current);
            if (result == null) return CurrentWeatherResponseDTO.from(farm.id(), current);
            return CurrentWeatherResponseDTO.from(farm.id(), current, result.cache());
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
        var result = weatherService.getForecastWithCache(farm.location());
        var weather = result == null ? weatherService.getForecast(farm.location()) : result.data();
        publishForecastAlerts(farm.id(), weather.forecasts());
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
                maximum, selected, result == null ? null : result.cache());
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

    private void publishCurrentAlerts(long farmId, com.aquasol.weather.dto.CurrentWeatherDTO weather) {
        if (alertPublisher == null || weather == null || weather.observedAt() == null) return;
        if (weather.temperature() >= heatThresholdC) alertPublisher.publish(farmId, "WEATHER_HEAT_WARNING", "HIGH",
                "Heat warning: " + weather.temperature() + " °C.", weather.observedAt(),
                Map.of("temperatureCelsius", Double.toString(weather.temperature())));
        if (weather.temperature() <= frostThresholdC) alertPublisher.publish(farmId, "WEATHER_FROST_WARNING", "HIGH",
                "Frost warning: " + weather.temperature() + " °C.", weather.observedAt(),
                Map.of("temperatureCelsius", Double.toString(weather.temperature())));
        if (weather.precipitation() != null && weather.precipitation() >= heavyRainThresholdMm)
            alertPublisher.publish(farmId, "WEATHER_HEAVY_RAIN_WARNING", "MEDIUM",
                    "Heavy rain observed: " + weather.precipitation() + " mm.", weather.observedAt(),
                    Map.of("precipitationMm", Double.toString(weather.precipitation())));
        if (weather.windSpeed() != null && weather.windSpeed() >= strongWindThresholdKph)
            alertPublisher.publish(farmId, "WEATHER_STRONG_WIND_WARNING", "MEDIUM",
                    "Strong wind observed: " + weather.windSpeed() + " km/h.", weather.observedAt(),
                    Map.of("windSpeedKph", Double.toString(weather.windSpeed())));
    }

    private void publishForecastAlerts(long farmId, List<WeatherForecastDTO> forecasts) {
        if (alertPublisher == null || forecasts == null) return;
        var dailyRain = new TreeMap<java.time.LocalDate, Double>();
        forecasts.stream().filter(item -> item.forecastDateTime() != null).forEach(item -> {
            var date = item.forecastDateTime().atZone(java.time.ZoneId.of("Africa/Casablanca")).toLocalDate();
            dailyRain.merge(date, item.precipitationAmount() == null ? 0 : item.precipitationAmount(), Double::sum);
        });
        var orderedDays = dailyRain.entrySet().stream().toList();
        for (int start = 0; droughtDays > 0 && start + droughtDays <= orderedDays.size(); start++) {
            boolean consecutiveDry = true;
            for (int offset = 0; offset < droughtDays; offset++) {
                var day = orderedDays.get(start + offset);
                if (day.getValue() >= droughtDailyRainMm
                        || (offset > 0 && !day.getKey().equals(orderedDays.get(start + offset - 1).getKey().plusDays(1)))) {
                    consecutiveDry = false;
                    break;
                }
            }
            if (consecutiveDry) {
                var firstDay = orderedDays.get(start).getKey();
                alertPublisher.publish(farmId, "WEATHER_DROUGHT_WARNING", "MEDIUM",
                        "Dry forecast: no significant rain is expected for " + droughtDays + " consecutive days.",
                        firstDay.atStartOfDay(java.time.ZoneId.of("Africa/Casablanca")).toInstant(),
                        Map.of("dryDays", Integer.toString(droughtDays),
                                "dailyRainThresholdMm", Double.toString(droughtDailyRainMm)));
                break;
            }
        }
        forecasts.forEach(item -> {
            if (item.forecastDateTime() == null) return;
            if (item.temperature() >= heatThresholdC) alertPublisher.publish(farmId, "WEATHER_HEAT_WARNING", "HIGH",
                    "Heat warning forecast: " + item.temperature() + " °C.", item.forecastDateTime(),
                    Map.of("temperatureCelsius", Double.toString(item.temperature()), "forecast", "true"));
            if (item.temperature() <= frostThresholdC) alertPublisher.publish(farmId, "WEATHER_FROST_WARNING", "HIGH",
                    "Frost warning forecast: " + item.temperature() + " °C.", item.forecastDateTime(),
                    Map.of("temperatureCelsius", Double.toString(item.temperature()), "forecast", "true"));
            if (item.precipitationAmount() != null && item.precipitationAmount() >= heavyRainThresholdMm)
                alertPublisher.publish(farmId, "WEATHER_HEAVY_RAIN_WARNING", "MEDIUM",
                        "Heavy rain forecast: " + item.precipitationAmount() + " mm.", item.forecastDateTime(),
                        Map.of("precipitationMm", Double.toString(item.precipitationAmount()), "forecast", "true"));
            if (item.windSpeed() != null && item.windSpeed() >= strongWindThresholdKph)
                alertPublisher.publish(farmId, "WEATHER_STRONG_WIND_WARNING", "MEDIUM",
                        "Strong wind forecast: " + item.windSpeed() + " km/h.", item.forecastDateTime(),
                        Map.of("windSpeedKph", Double.toString(item.windSpeed()), "forecast", "true"));
        });
    }
}
