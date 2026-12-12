package com.aquasol.water.api;

import java.time.Instant;

/**
 * AQUA-20 : eau disponible et consommation.
 * consumedLitersLast24h = quantite consommee pendant les 24 h (temps de la simulation) qui precedent
 * la derniere mesure, estimee en integrant le debit de consommation entre les mesures.
 */
public record WaterAvailabilityResponse(
        String tankId,
        Instant timestamp,
        double availableLiters,
        double consumptionLitersPerHour,
        double consumedLitersLast24h,
        Instant windowStart,
        double safetyReserveLiters) {
}
