package com.aquasol.simulation.solar;

import java.time.Instant;

/** Solar power and the energy generated over one simulated interval. */
public record SolarReading(
        String systemId,
        Long farmId,
        double powerWatts,
        double availableEnergyWh,
        double consumedEnergyWh,
        double storedEnergyWh,
        Instant timestamp) {

    public SolarReading(String systemId, Long farmId, double powerWatts, double availableEnergyWh, Instant timestamp) {
        this(systemId, farmId, powerWatts, availableEnergyWh, 0.0, 0.0, timestamp);
    }

    public SolarReading {
        if (systemId == null || systemId.isBlank()) {
            throw new IllegalArgumentException("systemId is required");
        }
        if (farmId == null || farmId <= 0) {
            throw new IllegalArgumentException("farmId must be a positive farm ID");
        }
        if (!Double.isFinite(powerWatts) || !Double.isFinite(availableEnergyWh)
                || !Double.isFinite(consumedEnergyWh) || !Double.isFinite(storedEnergyWh)
                || powerWatts < 0 || availableEnergyWh < 0 || consumedEnergyWh < 0 || storedEnergyWh < 0) {
            throw new IllegalArgumentException("Solar power and energy must be non-negative");
        }
        if (timestamp == null) {
            throw new IllegalArgumentException("timestamp is required");
        }
    }
}
