package com.aquasol.irrigation.recommendation.dto;

import com.aquasol.irrigation.recommendation.entity.IrrigationRecommendation;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** Stable public DTO used by create, list and details endpoints. */
public record RecommendationResponse(
        Long id,
        Long farmId,
        Long parcelId,
        String parcelName,
        boolean irrigationNeeded,
        Integer suggestedDurationMinutes,
        Double suggestedWaterVolumeLiters,
        String reason,
        RecommendationStatus status,
        Instant generatedAt,
        BigDecimal soilMoisturePercent,
        Instant soilMeasurementAt,
        String weatherSummary,
        Integer forecastPrecipitationProbabilityPercent,
        BigDecimal forecastPrecipitationAmountMm,
        Instant weatherRetrievedAt,
        String executionMode,
        Long irrigationId,
        Long scheduleId,
        Instant appliedAt) {

    public static RecommendationResponse from(IrrigationRecommendation recommendation) {
        return new RecommendationResponse(
                recommendation.getId(), recommendation.getFarmId(), recommendation.getParcelId(),
                recommendation.getParcelName(), recommendation.isIrrigationNeeded(),
                recommendation.getSuggestedDurationMinutes(), recommendation.getSuggestedWaterVolumeLiters(),
                recommendation.getReason(), recommendation.getStatus(), recommendation.getGeneratedAt(),
                recommendation.getSoilMoisturePercent(), recommendation.getSoilMeasurementAt(),
                recommendation.getWeatherSummary(), recommendation.getForecastPrecipitationProbabilityPercent(),
                recommendation.getForecastPrecipitationAmountMm(), recommendation.getWeatherRetrievedAt(),
                recommendation.getExecutionMode(), recommendation.getIrrigationId(), recommendation.getScheduleId(),
                recommendation.getAppliedAt());
    }
}
