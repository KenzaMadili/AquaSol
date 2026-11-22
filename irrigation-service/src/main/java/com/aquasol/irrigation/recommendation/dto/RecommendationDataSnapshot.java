package com.aquasol.irrigation.recommendation.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** Immutable inputs captured at generation time, kept with the recommendation for traceability. */
public record RecommendationDataSnapshot(
        Long farmId,
        Long parcelId,
        String parcelName,
        BigDecimal areaHectares,
        BigDecimal soilMoisturePercent,
        Instant soilMeasurementAt,
        String weatherSummary,
        Integer forecastPrecipitationProbabilityPercent,
        BigDecimal forecastPrecipitationAmountMm,
        Instant weatherRetrievedAt,
        boolean soilAvailable,
        boolean weatherAvailable) {}
