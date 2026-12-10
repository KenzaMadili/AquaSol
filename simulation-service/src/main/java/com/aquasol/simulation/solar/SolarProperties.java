package com.aquasol.simulation.solar;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuration for the solar production simulation. */
@ConfigurationProperties(prefix = "simulation.solar")
public record SolarProperties(
        int stepMinutes,
        String systemId,
        double peakPowerWatts,
        Long farmId,
        // false (default): measurements are stamped with the real clock, one tick = real time.
        // true (demo only): simulated time advances by stepMinutes at every tick, so a whole
        // day of production can be shown in a few minutes (timestamps then run ahead of real time).
        boolean accelerated) {

    public SolarProperties {
        if (stepMinutes <= 0) {
            throw new IllegalArgumentException("stepMinutes must be greater than zero");
        }
        if (systemId == null || systemId.isBlank()) {
            throw new IllegalArgumentException("systemId is required");
        }
        if (!Double.isFinite(peakPowerWatts) || peakPowerWatts <= 0) {
            throw new IllegalArgumentException("peakPowerWatts must be a positive finite value");
        }
        if (farmId == null || farmId <= 0) {
            throw new IllegalArgumentException("farmId must be a positive farm ID");
        }
    }
}
