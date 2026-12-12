package com.aquasol.water.ingest;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Format du message publie par le Simulation Service (routing key simulation.water).
 * DTO propre au Water Service : on ignore les champs inconnus pour rester compatible si
 * le Simulation Service ajoute des champs plus tard.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WaterMessage(
        String tankId,
        Instant timestamp,
        Double capacityLiters,
        Double levelLiters,
        Double levelPercent,
        Double availableLiters,
        Double consumptionLitersPerHour) {
}
