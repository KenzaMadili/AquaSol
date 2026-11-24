package com.aquasol.dashboard.api;

import java.time.Instant;
import java.util.List;

/** Totaux solaires de la ferme et detail par installation. Un total est nul si au moins une installation manque. */
public record SolarSummaryDTO(
        int installationCount,
        Double currentPower,
        String powerUnit,
        Double lastIntervalEnergy,
        String energyUnit,
        Instant measuredAt,
        List<SolarInstallationSummaryDTO> installations) {
}
