package com.aquasol.irrigation.recommendation.entity;

import com.aquasol.irrigation.recommendation.dto.RecommendationDataSnapshot;
import com.aquasol.irrigation.recommendation.engine.RecommendationEngine;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "irrigation_recommendations", indexes = {
        @Index(name = "idx_recommendation_owner_created", columnList = "user_id, generated_at"),
        @Index(name = "idx_recommendation_parcel_created", columnList = "parcel_id, generated_at")
})
public class IrrigationRecommendation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version
    private Long version;

    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(name = "farm_id", nullable = false)
    private Long farmId;
    @Column(name = "parcel_id", nullable = false)
    private Long parcelId;
    private String parcelName;
    private BigDecimal areaHectares;

    @Column(nullable = false)
    private boolean irrigationNeeded;
    private Integer suggestedDurationMinutes;
    private Double suggestedWaterVolumeLiters;
    @Column(nullable = false, length = 2000)
    private String reason;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RecommendationStatus status;
    @Column(nullable = false)
    private Instant generatedAt;

    private BigDecimal soilMoisturePercent;
    private Instant soilMeasurementAt;
    @Column(length = 500)
    private String weatherSummary;
    private Integer forecastPrecipitationProbabilityPercent;
    private BigDecimal forecastPrecipitationAmountMm;
    private Instant weatherRetrievedAt;
    @Column(length = 30)
    private String solarStatus;
    private Double solarCurrentPowerWatts;
    private Double solarProducedEnergyWh;
    private Instant solarMeasuredAt;

    @Column(length = 200)
    private String cropName;
    @Column(length = 30)
    private String cropStatus;
    private java.time.LocalDate cropPlantingDate;
    private String waterTankId;
    private Double availableWaterLiters;
    private Instant waterMeasuredAt;

    @Column(length = 20)
    private String executionMode;
    private Long irrigationId;
    private Long scheduleId;
    private Instant appliedAt;

    protected IrrigationRecommendation() {}

    public IrrigationRecommendation(
            Long userId,
            RecommendationDataSnapshot snapshot,
            RecommendationEngine.Decision decision,
            Instant generatedAt) {
        this.userId = userId;
        this.farmId = snapshot.farmId();
        this.parcelId = snapshot.parcelId();
        this.parcelName = snapshot.parcelName();
        this.areaHectares = snapshot.areaHectares();
        this.irrigationNeeded = decision.irrigationNeeded();
        this.suggestedDurationMinutes = decision.suggestedDurationMinutes();
        this.suggestedWaterVolumeLiters = decision.suggestedWaterVolumeLiters();
        this.reason = decision.reason();
        this.status = decision.status();
        this.generatedAt = generatedAt;
        this.soilMoisturePercent = snapshot.soilMoisturePercent();
        this.soilMeasurementAt = snapshot.soilMeasurementAt();
        this.weatherSummary = snapshot.weatherSummary();
        this.forecastPrecipitationProbabilityPercent = snapshot.forecastPrecipitationProbabilityPercent();
        this.forecastPrecipitationAmountMm = snapshot.forecastPrecipitationAmountMm();
        this.weatherRetrievedAt = snapshot.weatherRetrievedAt();
        this.solarStatus = snapshot.solarStatus();
        this.solarCurrentPowerWatts = snapshot.solarCurrentPowerWatts();
        this.solarProducedEnergyWh = snapshot.solarProducedEnergyWh();
        this.solarMeasuredAt = snapshot.solarMeasuredAt();
        this.cropName = snapshot.cropName();
        this.cropStatus = snapshot.cropStatus();
        this.cropPlantingDate = snapshot.cropPlantingDate();
        this.waterTankId = snapshot.waterTankId();
        this.availableWaterLiters = snapshot.availableWaterLiters();
        this.waterMeasuredAt = snapshot.waterMeasuredAt();
    }

    public void markApplied(String mode, Long irrigationId, Long scheduleId, Instant appliedAt) {
        this.executionMode = mode;
        this.irrigationId = irrigationId;
        this.scheduleId = scheduleId;
        this.appliedAt = appliedAt;
        this.status = "SCHEDULED".equals(mode) ? RecommendationStatus.SCHEDULED : RecommendationStatus.APPLIED;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getFarmId() { return farmId; }
    public Long getParcelId() { return parcelId; }
    public String getParcelName() { return parcelName; }
    public BigDecimal getAreaHectares() { return areaHectares; }
    public boolean isIrrigationNeeded() { return irrigationNeeded; }
    public Integer getSuggestedDurationMinutes() { return suggestedDurationMinutes; }
    public Double getSuggestedWaterVolumeLiters() { return suggestedWaterVolumeLiters; }
    public String getReason() { return reason; }
    public RecommendationStatus getStatus() { return status; }
    public Instant getGeneratedAt() { return generatedAt; }
    public BigDecimal getSoilMoisturePercent() { return soilMoisturePercent; }
    public Instant getSoilMeasurementAt() { return soilMeasurementAt; }
    public String getWeatherSummary() { return weatherSummary; }
    public Integer getForecastPrecipitationProbabilityPercent() { return forecastPrecipitationProbabilityPercent; }
    public BigDecimal getForecastPrecipitationAmountMm() { return forecastPrecipitationAmountMm; }
    public Instant getWeatherRetrievedAt() { return weatherRetrievedAt; }
    public String getSolarStatus() { return solarStatus; }
    public Double getSolarCurrentPowerWatts() { return solarCurrentPowerWatts; }
    public Double getSolarProducedEnergyWh() { return solarProducedEnergyWh; }
    public Instant getSolarMeasuredAt() { return solarMeasuredAt; }
    public String getCropName() { return cropName; }
    public String getCropStatus() { return cropStatus; }
    public java.time.LocalDate getCropPlantingDate() { return cropPlantingDate; }
    public String getWaterTankId() { return waterTankId; }
    public Double getAvailableWaterLiters() { return availableWaterLiters; }
    public Instant getWaterMeasuredAt() { return waterMeasuredAt; }
    public String getExecutionMode() { return executionMode; }
    public Long getIrrigationId() { return irrigationId; }
    public Long getScheduleId() { return scheduleId; }
    public Instant getAppliedAt() { return appliedAt; }
}
