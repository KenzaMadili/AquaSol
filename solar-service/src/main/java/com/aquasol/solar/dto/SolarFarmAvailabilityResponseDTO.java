package com.aquasol.solar.dto;

import java.time.Instant;

/** Farm-level gross solar production and measurement freshness. Net energy is null until consumption/storage are measured. */
public record SolarFarmAvailabilityResponseDTO(
        Long farmId,
        int installationCount,
        int freshInstallationCount,
        String status,
        String reason,
        Double currentPowerWatts,
        String powerUnit,
        Double producedEnergyWh,
        String energyUnit,
        Double netAvailableEnergyWh,
        String netEnergyReason,
        Instant measuredAt,
        Instant periodStart,
        Instant periodEnd) { }
