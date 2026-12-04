package com.aquasol.irrigation.config;

import com.aquasol.irrigation.recommendation.engine.CropProfiles;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;

/** Agronomic parameters are deliberately unset until the AquaSol team validates them. */
@Component
@ConfigurationProperties(prefix = "aquasol.recommendation")
public class RecommendationPolicyProperties {
    private BigDecimal soilMoistureThresholdPercent;
    private BigDecimal millimetersPerMoistureDeficitPoint;
    private BigDecimal pumpFlowLitersPerMinute;
    private Integer rainProbabilityThresholdPercent;
    private BigDecimal rainPrecipitationThresholdMm;
    private Duration maximumSoilMeasurementAge = Duration.ofHours(2);
    private Duration maximumWeatherAge = Duration.ofHours(3);
    private Duration maximumWaterMeasurementAge = Duration.ofHours(1);

    public BigDecimal getSoilMoistureThresholdPercent() { return soilMoistureThresholdPercent; }
    public void setSoilMoistureThresholdPercent(BigDecimal value) { soilMoistureThresholdPercent = value; }
    public BigDecimal getMillimetersPerMoistureDeficitPoint() { return millimetersPerMoistureDeficitPoint; }
    public void setMillimetersPerMoistureDeficitPoint(BigDecimal value) { millimetersPerMoistureDeficitPoint = value; }
    public BigDecimal getPumpFlowLitersPerMinute() { return pumpFlowLitersPerMinute; }
    public void setPumpFlowLitersPerMinute(BigDecimal value) { pumpFlowLitersPerMinute = value; }
    public Integer getRainProbabilityThresholdPercent() { return rainProbabilityThresholdPercent; }
    public void setRainProbabilityThresholdPercent(Integer value) { rainProbabilityThresholdPercent = value; }
    public BigDecimal getRainPrecipitationThresholdMm() { return rainPrecipitationThresholdMm; }
    public void setRainPrecipitationThresholdMm(BigDecimal value) { rainPrecipitationThresholdMm = value; }
    public Duration getMaximumSoilMeasurementAge() { return maximumSoilMeasurementAge; }
    public void setMaximumSoilMeasurementAge(Duration value) { maximumSoilMeasurementAge = value; }
    public Duration getMaximumWeatherAge() { return maximumWeatherAge; }
    public void setMaximumWeatherAge(Duration value) { maximumWeatherAge = value; }
    public Duration getMaximumWaterMeasurementAge() { return maximumWaterMeasurementAge; }
    public void setMaximumWaterMeasurementAge(Duration value) { maximumWaterMeasurementAge = value; }

    /**
     * Reglages adaptes a la culture : son seuil d'humidite, et le dosage de base multiplie par son besoin en eau.
     * Sans seuil general configure, ou pour une culture inconnue, les reglages generaux sont gardes tels quels.
     */
    public RecommendationPolicyProperties forCrop(String cropName) {
        if (soilMoistureThresholdPercent == null) {
            return this;
        }
        return CropProfiles.find(cropName).map(profile -> {
            RecommendationPolicyProperties adapted = copy();
            adapted.soilMoistureThresholdPercent = profile.thresholdPercent();
            if (millimetersPerMoistureDeficitPoint != null) {
                adapted.millimetersPerMoistureDeficitPoint =
                        millimetersPerMoistureDeficitPoint.multiply(profile.waterNeedFactor());
            }
            return adapted;
        }).orElse(this);
    }

    private RecommendationPolicyProperties copy() {
        RecommendationPolicyProperties copy = new RecommendationPolicyProperties();
        copy.soilMoistureThresholdPercent = soilMoistureThresholdPercent;
        copy.millimetersPerMoistureDeficitPoint = millimetersPerMoistureDeficitPoint;
        copy.pumpFlowLitersPerMinute = pumpFlowLitersPerMinute;
        copy.rainProbabilityThresholdPercent = rainProbabilityThresholdPercent;
        copy.rainPrecipitationThresholdMm = rainPrecipitationThresholdMm;
        copy.maximumSoilMeasurementAge = maximumSoilMeasurementAge;
        copy.maximumWeatherAge = maximumWeatherAge;
        copy.maximumWaterMeasurementAge = maximumWaterMeasurementAge;
        return copy;
    }

    public boolean isRainfallRuleConfigured() {
        return rainProbabilityThresholdPercent != null && rainPrecipitationThresholdMm != null;
    }
}
