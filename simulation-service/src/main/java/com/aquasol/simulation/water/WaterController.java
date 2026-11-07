package com.aquasol.simulation.water;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
