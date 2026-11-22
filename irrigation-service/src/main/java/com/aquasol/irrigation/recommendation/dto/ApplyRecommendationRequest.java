package com.aquasol.irrigation.recommendation.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record ApplyRecommendationRequest(
        @NotNull ExecutionMode executionMode,
        @NotNull Boolean confirmation,
        Instant scheduledAt) {}
