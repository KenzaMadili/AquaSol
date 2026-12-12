package com.aquasol.irrigation.recommendation.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Immutable service inputs captured at generation time for traceable recommendations. */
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
        boolean weatherAvailable,
        String solarStatus,
        Double solarCurrentPowerWatts,
        Double solarProducedEnergyWh,
        Instant solarMeasuredAt,
        String cropName,
        String cropStatus,
        LocalDate cropPlantingDate,
        String waterTankId,
        Double availableWaterLiters,
        Instant waterMeasuredAt) {

    /** Backward-compatible constructor for callers that already provide solar facts. */
    public RecommendationDataSnapshot(Long farmId, Long parcelId, String parcelName, BigDecimal areaHectares,
            BigDecimal soilMoisturePercent, Instant soilMeasurementAt, String weatherSummary,
            Integer forecastPrecipitationProbabilityPercent, BigDecimal forecastPrecipitationAmountMm,
            Instant weatherRetrievedAt, boolean soilAvailable, boolean weatherAvailable, String solarStatus,
            Double solarCurrentPowerWatts, Double solarProducedEnergyWh, Instant solarMeasuredAt) {
        this(farmId, parcelId, parcelName, areaHectares, soilMoisturePercent, soilMeasurementAt,
                weatherSummary, forecastPrecipitationProbabilityPercent, forecastPrecipitationAmountMm,
                weatherRetrievedAt, soilAvailable, weatherAvailable, solarStatus, solarCurrentPowerWatts,
                solarProducedEnergyWh, solarMeasuredAt, null, null, null, null, null, null);
    }

    /** Backward-compatible constructor for callers that predate solar, crop and water facts. */
    public RecommendationDataSnapshot(Long farmId, Long parcelId, String parcelName, BigDecimal areaHectares,
            BigDecimal soilMoisturePercent, Instant soilMeasurementAt, String weatherSummary,
            Integer forecastPrecipitationProbabilityPercent, BigDecimal forecastPrecipitationAmountMm,
            Instant weatherRetrievedAt, boolean soilAvailable, boolean weatherAvailable) {
        this(farmId, parcelId, parcelName, areaHectares, soilMoisturePercent, soilMeasurementAt,
                weatherSummary, forecastPrecipitationProbabilityPercent, forecastPrecipitationAmountMm,
                weatherRetrievedAt, soilAvailable, weatherAvailable, "UNAVAILABLE", null, null, null,
                null, null, null, null, null, null);
    }
}
