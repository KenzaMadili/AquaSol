package com.aquasol.simulation.soil.controller;

import com.aquasol.simulation.soil.dto.SoilMoistureEventDTO;
import com.aquasol.simulation.soil.service.SoilMoistureSimulationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/simulation/soil")
public class SoilMoistureSimulationController {

    private final SoilMoistureSimulationService simulationService;

    public SoilMoistureSimulationController(SoilMoistureSimulationService simulationService) {
        this.simulationService = simulationService;
    }

    /**
     * Latest soil moisture measurement of every simulated parcel.
     */
    @GetMapping("/moisture")
    public ResponseEntity<List<SoilMoistureEventDTO>> getLatestMeasurements() {
        return ResponseEntity.ok(simulationService.getLatestEvents());
    }

    /**
     * Latest soil moisture measurement of one parcel, or 404 if none exists yet.
     */
    @GetMapping("/moisture/{parcelId}")
    public ResponseEntity<SoilMoistureEventDTO> getLatestMeasurement(@PathVariable Long parcelId) {
        return simulationService.getLatestEvent(parcelId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Manually generate and publish one measurement for every configured parcel.
     * Useful for local testing; scheduled generation runs separately.
     */
    @PostMapping("/generate")
    public ResponseEntity<List<SoilMoistureEventDTO>> generateMeasurements() {
        return ResponseEntity.ok(simulationService.generateAndPublishAll());
    }
}
