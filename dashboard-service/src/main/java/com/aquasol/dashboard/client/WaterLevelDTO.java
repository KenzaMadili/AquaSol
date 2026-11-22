package com.aquasol.dashboard.client;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Reponse de GET /api/water/level. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WaterLevelDTO(String tankId, Instant timestamp, Double capacityLiters, Double levelLiters, Double levelPercent,
        Double criticalLevelPercent, Boolean belowCriticalLevel) {
}
