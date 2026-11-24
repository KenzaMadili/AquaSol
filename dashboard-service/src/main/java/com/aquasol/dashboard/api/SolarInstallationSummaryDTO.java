package com.aquasol.dashboard.api;

import java.time.Instant;

/** Mesures de production et fraicheur d'une installation de la ferme. */
public record SolarInstallationSummaryDTO(
        String installationId,
        Double currentPower,
        String powerUnit,
        Double lastIntervalEnergy,
        String energyUnit,
        Instant measuredAt,
        DataStatus status,
        String reason) {
}
