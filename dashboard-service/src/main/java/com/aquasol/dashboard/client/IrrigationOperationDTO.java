package com.aquasol.dashboard.client;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record IrrigationOperationDTO(Long irrigationId, Long scheduleId, Long parcelId, Long pumpId,
                                    String operationType, String status, LocalDateTime scheduledAt,
                                    LocalDateTime startedAt, LocalDateTime stoppedAt, Integer durationMinutes,
                                    Integer plannedDurationMinutes, Double waterVolume) {
}
