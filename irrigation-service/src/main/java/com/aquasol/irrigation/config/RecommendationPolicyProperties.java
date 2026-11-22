package com.aquasol.irrigation.config;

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

    public boolean isRainfallRuleConfigured() {
        return rainProbabilityThresholdPercent != null && rainPrecipitationThresholdMm != null;
    }
}
