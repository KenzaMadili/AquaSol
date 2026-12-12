package com.aquasol.simulation.soil.model;

import java.time.Instant;

/**
 * Internal representation of one simulated soil moisture measurement.
 */
public record SoilMoistureReading(
        Long parcelId,
        double moisturePercent,
        Instant generatedAt
) {
}