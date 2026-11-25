package com.aquasol.dashboard.client;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Reponse de GET /api/water/availability. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WaterAvailabilityDTO(String tankId, Instant timestamp, Double availableLiters, Double consumptionLitersPerHour,
        Double consumedLitersLast24h) {
}
