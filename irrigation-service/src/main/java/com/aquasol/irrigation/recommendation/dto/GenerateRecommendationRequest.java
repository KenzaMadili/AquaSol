package com.aquasol.irrigation.recommendation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GenerateRecommendationRequest(
        @NotNull @Positive Long parcelId
) {
}
