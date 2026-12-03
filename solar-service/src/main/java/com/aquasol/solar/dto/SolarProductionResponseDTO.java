package com.aquasol.solar.dto;

import java.time.Instant;

public record SolarProductionResponseDTO(String installationId, Double currentPower, Double energyProduced,
                                         String powerUnit, String energyUnit, Instant measuredAt,
                                         String dataStatus, String dataReason) { }
