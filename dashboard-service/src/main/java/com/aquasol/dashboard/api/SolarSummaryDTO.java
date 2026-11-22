package com.aquasol.dashboard.api;

import java.time.Instant;

/** Solaire : derniere puissance et derniere energie d intervalle (brute), avec leurs unites. */
public record SolarSummaryDTO(
        String installationId,
        Double currentPower,
        String powerUnit,
        Double lastIntervalEnergy,
        String energyUnit,
        Instant measuredAt) {
}
