package com.aquasol.irrigation.dto;

import java.time.LocalDateTime;

public record IrrigationHistoryItemDTO(
        Long irrigationId,
        Long scheduleId,
        Long parcelId,
        Long pumpId,
        String operationType,
        String status,
        LocalDateTime scheduledAt,
        LocalDateTime startedAt,
        LocalDateTime stoppedAt,
        Integer durationMinutes,
        Integer plannedDurationMinutes,
        Double waterVolume
) {
}