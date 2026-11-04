package com.aquasol.simulation.soil.dto;

import java.time.Instant;

/**
 * Event contract sent to the Soil Service through RabbitMQ.
 * Keep this payload stable and coordinate changes with the Soil Service team.
 */
public record SoilMoistureEventDTO(
        Long parcelId,
        double moisturePercent,
        Instant generatedAt
) {
}