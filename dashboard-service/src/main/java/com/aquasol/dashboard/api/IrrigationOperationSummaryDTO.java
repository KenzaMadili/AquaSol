package com.aquasol.dashboard.api;

import java.time.LocalDateTime;

/** Resume d'une operation sans exposer l'entite de persistance d'Irrigation Service. */
public record IrrigationOperationSummaryDTO(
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
        Double waterVolume) {
}
