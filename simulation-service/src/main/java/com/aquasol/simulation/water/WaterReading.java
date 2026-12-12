package com.aquasol.simulation.water;

import java.time.Instant;

/**
 * Format des donnees d'eau simulees (message RabbitMQ + reponse REST).
 *
 * Contraintes :
 *  - 0 <= levelLiters <= capacityLiters
 *  - levelPercent = levelLiters / capacityLiters * 100
 *  - availableLiters = max(0, levelLiters - reserve minimale)
 *  - consumptionLitersPerHour >= 0
 *  - timestamp : ISO-8601, UTC
 */
public record WaterReading(
        String tankId,
        Instant timestamp,
        double capacityLiters,
        double levelLiters,
        double levelPercent,
        double availableLiters,
        double consumptionLitersPerHour) {

    public WaterReading {
        if (tankId == null || tankId.isBlank()) {
            throw new IllegalArgumentException("tankId obligatoire");
        }
        if (timestamp == null) {
            throw new IllegalArgumentException("timestamp obligatoire");
        }
        if (capacityLiters <= 0) {
            throw new IllegalArgumentException("capacityLiters doit etre > 0");
        }
        if (levelLiters < 0 || levelLiters > capacityLiters) {
            throw new IllegalArgumentException("levelLiters hors de [0, capacite] : " + levelLiters);
        }
        if (levelPercent < 0 || levelPercent > 100) {
            throw new IllegalArgumentException("levelPercent hors de [0, 100] : " + levelPercent);
        }
        if (availableLiters < 0 || availableLiters > levelLiters) {
            throw new IllegalArgumentException("availableLiters incoherent : " + availableLiters);
        }
        if (consumptionLitersPerHour < 0) {
            throw new IllegalArgumentException("consumptionLitersPerHour doit etre >= 0");
        }
    }
}
