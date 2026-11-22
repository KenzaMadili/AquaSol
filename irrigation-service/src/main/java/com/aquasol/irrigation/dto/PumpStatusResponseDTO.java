
package com.aquasol.irrigation.dto;

import com.aquasol.irrigation.enums.PumpStatus;

import java.time.Instant;

public record PumpStatusResponseDTO(
        Long pumpId,
        PumpStatus status,
        Instant lastUpdatedAt,
        Long associatedParcelId,
        Long activeIrrigationId,
        boolean stale,
        String message
) {
}