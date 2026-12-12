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
        Instant appliedAt,
        String solarStatus,
        Double solarCurrentPowerWatts,
        Double solarProducedEnergyWh,
        Instant solarMeasuredAt,
        String cropName,
        String cropStatus,
        java.time.LocalDate cropPlantingDate,
        String waterTankId,
        Double availableWaterLiters,
        Instant waterMeasuredAt) {

    /** Backward-compatible constructor for callers that predate solar availability fields. */
    public RecommendationResponse(
            Long id, Long farmId, Long parcelId, String parcelName, boolean irrigationNeeded,
            Integer suggestedDurationMinutes, Double suggestedWaterVolumeLiters, String reason,
            RecommendationStatus status, Instant generatedAt, BigDecimal soilMoisturePercent,
            Instant soilMeasurementAt, String weatherSummary,
            Integer forecastPrecipitationProbabilityPercent, BigDecimal forecastPrecipitationAmountMm,
            Instant weatherRetrievedAt, String executionMode, Long irrigationId, Long scheduleId, Instant appliedAt) {
        this(id, farmId, parcelId, parcelName, irrigationNeeded, suggestedDurationMinutes,
                suggestedWaterVolumeLiters, reason, status, generatedAt, soilMoisturePercent,
                soilMeasurementAt, weatherSummary, forecastPrecipitationProbabilityPercent,
                forecastPrecipitationAmountMm, weatherRetrievedAt, executionMode, irrigationId,
                scheduleId, appliedAt, "UNAVAILABLE", null, null, null, null, null, null, null, null, null);
    }
    /** Backward-compatible constructor for callers that already provide solar facts. */
    public RecommendationResponse(Long id, Long farmId, Long parcelId, String parcelName,
            boolean irrigationNeeded, Integer suggestedDurationMinutes, Double suggestedWaterVolumeLiters,
            String reason, RecommendationStatus status, Instant generatedAt, BigDecimal soilMoisturePercent,
            Instant soilMeasurementAt, String weatherSummary, Integer forecastPrecipitationProbabilityPercent,
            BigDecimal forecastPrecipitationAmountMm, Instant weatherRetrievedAt, String executionMode,
            Long irrigationId, Long scheduleId, Instant appliedAt, String solarStatus,
            Double solarCurrentPowerWatts, Double solarProducedEnergyWh, Instant solarMeasuredAt) {
        this(id, farmId, parcelId, parcelName, irrigationNeeded, suggestedDurationMinutes, suggestedWaterVolumeLiters,
                reason, status, generatedAt, soilMoisturePercent, soilMeasurementAt, weatherSummary,
                forecastPrecipitationProbabilityPercent, forecastPrecipitationAmountMm, weatherRetrievedAt,
                executionMode, irrigationId, scheduleId, appliedAt, solarStatus, solarCurrentPowerWatts,
                solarProducedEnergyWh, solarMeasuredAt, null, null, null, null, null, null);
    }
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
                recommendation.getAppliedAt(), recommendation.getSolarStatus(),
                recommendation.getSolarCurrentPowerWatts(), recommendation.getSolarProducedEnergyWh(),
                recommendation.getSolarMeasuredAt(), recommendation.getCropName(), recommendation.getCropStatus(),
                recommendation.getCropPlantingDate(), recommendation.getWaterTankId(), recommendation.getAvailableWaterLiters(),
                recommendation.getWaterMeasuredAt());
    }
}
