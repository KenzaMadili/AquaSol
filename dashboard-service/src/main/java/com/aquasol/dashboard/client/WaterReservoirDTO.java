package com.aquasol.dashboard.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Element de GET /api/water/reservoirs?farmId= : une cuve rattachee a la ferme. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WaterReservoirDTO(String tankId, Long farmId) {
}
