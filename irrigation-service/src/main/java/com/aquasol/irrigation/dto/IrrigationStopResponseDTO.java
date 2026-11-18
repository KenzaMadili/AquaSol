
package com.aquasol.irrigation.dto;

import com.aquasol.irrigation.enums.IrrigationStatus;
import java.time.LocalDateTime;

public record IrrigationStopResponseDTO(
        Long irrigationId,
        IrrigationStatus status,
        LocalDateTime stoppedAt,
        String message
) {
}