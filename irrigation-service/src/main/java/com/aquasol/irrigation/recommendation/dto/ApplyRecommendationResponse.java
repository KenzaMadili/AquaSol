package com.aquasol.irrigation.recommendation.dto;

import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;

import java.time.Instant;

public record ApplyRecommendationResponse(
        Long recommendationId,
        Long irrigationId,
        Long scheduleId,
        RecommendationStatus status,
        Instant appliedAt,
        ExecutionMode executionMode,
        String message) {}
