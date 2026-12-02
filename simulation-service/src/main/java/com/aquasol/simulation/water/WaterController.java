package com.aquasol.simulation.water;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;

@RestController
@RequestMapping("/api/simulation/water")
public class WaterController {

    private final WaterSimulator simulator;

    public WaterController(WaterSimulator simulator) {
        this.simulator = simulator;
    }

    /** Derniere mesure d'eau simulee. */
    @GetMapping("/current")
    public WaterReading current() {
        return simulator.current();
    }

    @GetMapping("/pump/status")
    public PumpStatus pumpStatus() {
        return new PumpStatus(simulator.isPumping(), simulator.solarStoredEnergyWh());
    }

    @PostMapping("/pump/start")
    public WaterReading startPump() {
        String notReady = simulator.pumpReadiness();
        if (notReady != null || !simulator.startPump()) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, notReady == null ? "Pump could not be started." : notReady);
        return simulator.current();
    }

    @PostMapping("/pump/stop")
    public WaterReading stopPump() {
        simulator.stopPump();
        return simulator.current();
    }
}
