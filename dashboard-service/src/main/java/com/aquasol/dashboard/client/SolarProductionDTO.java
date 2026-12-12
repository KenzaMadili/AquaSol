package com.aquasol.dashboard.client;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Reponse de GET /api/solar/installations/{id}/production (valeurs nulles si pas de mesure). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SolarProductionDTO(String installationId, Double currentPower, Double energyProduced, String powerUnit,
        String energyUnit, Instant measuredAt) {
}
