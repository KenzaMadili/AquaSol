package com.aquasol.simulation.solar;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/simulation/solar")
public class SolarController {

    private final SolarSimulator simulator;

    public SolarController(SolarSimulator simulator) {
        this.simulator = simulator;
    }

    @GetMapping("/current")
    public SolarReading current() {
        return simulator.current();
    }
}
