package com.aquasol.simulation.weather.controller;

import com.aquasol.simulation.weather.dto.WeatherEventDTO;
import com.aquasol.simulation.weather.service.WeatherSimulationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/simulations/weather")
public class WeatherSimulationController {

    private final WeatherSimulationService weatherSimulationService;

    public WeatherSimulationController(WeatherSimulationService weatherSimulationService) {
        this.weatherSimulationService = weatherSimulationService;
    }

    /**
     * Manually generate and publish one weather event.
     * Useful for local testing; scheduled generation runs separately.
     */
    @PostMapping("/generate")
    public ResponseEntity<WeatherEventDTO> generateWeather() {
        return ResponseEntity.ok(weatherSimulationService.generateAndPublish());
    }
}
