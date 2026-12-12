package com.aquasol.solar.ingest;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/** Actual event published by simulation-service: one power and one interval-energy value per tick. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SolarSimulatorEvent(String systemId, Long farmId, Double powerWatts,
                                  Double availableEnergyWh, Double consumedEnergyWh,
                                  Double storedEnergyWh, Instant timestamp) {
    public SolarSimulatorEvent(String systemId, Long farmId, Double powerWatts,
                               Double availableEnergyWh, Instant timestamp) {
        this(systemId, farmId, powerWatts, availableEnergyWh, null, null, timestamp);
    }
}
