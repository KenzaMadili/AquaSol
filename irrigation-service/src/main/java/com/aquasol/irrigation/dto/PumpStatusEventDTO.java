
package com.aquasol.irrigation.dto;

import com.aquasol.irrigation.enums.PumpStatus;

import java.time.Instant;

public record PumpStatusEventDTO(
        Long pumpId,
        PumpStatus status,
        Instant measuredAt,
        String eventId
) {
}