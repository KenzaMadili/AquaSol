
package com.aquasol.irrigation.dto;

import com.aquasol.irrigation.enums.IrrigationScheduleStatus;

import java.time.Instant;

public record ScheduledIrrigationResponseDTO(
        Long id,
        Long parcelId,
        Instant scheduledAt,
        Integer durationMinutes,
        IrrigationScheduleStatus status,
        Instant createdAt,
        String message
) {
}