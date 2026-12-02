package com.aquasol.irrigation.recommendation.engine;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import com.aquasol.irrigation.recommendation.dto.RecommendationDataSnapshot;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationEngineTest {
    private static final Instant NOW = Instant.parse("2030-01-01T12:00:00Z");
    private final RecommendationEngine engine = new RecommendationEngine();

    @Test
    void recommendsWithAnExplainableIndicativeVolumeAndDuration() {
        RecommendationPolicyProperties policy = policy();
        policy.setMillimetersPerMoistureDeficitPoint(new BigDecimal("1"));
        policy.setPumpFlowLitersPerMinute(new BigDecimal("10"));

        RecommendationEngine.Decision result = engine.evaluate(snapshotWithWater("20", NOW, 60000), policy, NOW);

        assertThat(result.status()).isEqualTo(RecommendationStatus.READY);
        assertThat(result.irrigationNeeded()).isTrue();
        assertThat(result.suggestedWaterVolumeLiters()).isEqualTo(50000.0);
        assertThat(result.suggestedDurationMinutes()).isEqualTo(5000);
        assertThat(result.reason()).contains("20 %", "30 %", "sans démarrage automatique");
    }

    @Test
    void refusesVolumeWhenWaterMeasurementIsMissingOrInsufficient() {
        RecommendationPolicyProperties policy = policy();
        policy.setMillimetersPerMoistureDeficitPoint(BigDecimal.ONE);

        assertThat(engine.evaluate(snapshot("20", NOW), policy, NOW).status())
                .isEqualTo(RecommendationStatus.INSUFFICIENT_DATA);
        assertThat(engine.evaluate(snapshotWithWater("20", NOW, 49999), policy, NOW).status())
                .isEqualTo(RecommendationStatus.INSUFFICIENT_DATA);
    }

    @Test
    void doesNotRecommendWhenMoistureMeetsThreshold() {
        RecommendationEngine.Decision result = engine.evaluate(snapshot("30", NOW), policy(), NOW);
        assertThat(result.calculable()).isTrue();
        assertThat(result.irrigationNeeded()).isFalse();
        assertThat(result.suggestedDurationMinutes()).isNull();
    }

    @Test
    void rejectsMissingThresholdInsteadOfInventingOne() {
        RecommendationEngine.Decision result = engine.evaluate(snapshot("20", NOW), new RecommendationPolicyProperties(), NOW);
        assertThat(result.status()).isEqualTo(RecommendationStatus.INSUFFICIENT_DATA);
        assertThat(result.reason()).contains("doit être validé par l'équipe");
    }

    @Test
    void reportsMissingAndStaleSoilMeasurementsAsNotCalculable() {
        assertThat(engine.evaluate(snapshot(null, NOW), policy(), NOW).status())
                .isEqualTo(RecommendationStatus.INSUFFICIENT_DATA);
        assertThat(engine.evaluate(snapshot("20", NOW.minusSeconds(3 * 3600)), policy(), NOW).reason())
                .contains("trop ancienne");
    }

    @Test
    void usesConfiguredForecastRuleToDeferForMaterialRain() {
        RecommendationPolicyProperties policy = policy();
        policy.setRainProbabilityThresholdPercent(70);
        policy.setRainPrecipitationThresholdMm(new BigDecimal("5"));
        RecommendationDataSnapshot wetForecast = new RecommendationDataSnapshot(
                1L, 2L, "Nord", new BigDecimal("0.5"), new BigDecimal("20"), NOW,
                "Pluie", 80, new BigDecimal("6"), NOW, true, true);

        RecommendationEngine.Decision result = engine.evaluate(wetForecast, policy, NOW);
        assertThat(result.irrigationNeeded()).isFalse();
        assertThat(result.reason()).contains("irrigation différée", "Pluie");
    }

    @Test
    void requiresFreshForecastOnlyWhenRainRuleHasBeenConfigured() {
        RecommendationPolicyProperties policy = policy();
        policy.setRainProbabilityThresholdPercent(70);
        policy.setRainPrecipitationThresholdMm(new BigDecimal("5"));
        RecommendationDataSnapshot noForecast = new RecommendationDataSnapshot(
                1L, 2L, "Nord", new BigDecimal("0.5"), new BigDecimal("20"), NOW,
                null, null, null, null, true, false);

        assertThat(engine.evaluate(noForecast, policy, NOW).status())
                .isEqualTo(RecommendationStatus.INSUFFICIENT_DATA);
    }

    private RecommendationPolicyProperties policy() {
        RecommendationPolicyProperties properties = new RecommendationPolicyProperties();
        properties.setSoilMoistureThresholdPercent(new BigDecimal("30"));
        return properties;
    }

    private RecommendationDataSnapshot snapshot(String moisture, Instant measuredAt) {
        return new RecommendationDataSnapshot(1L, 2L, "Nord", new BigDecimal("0.5"),
                moisture == null ? null : new BigDecimal(moisture), measuredAt,
                "Nuageux, 20 % pluie, 1 mm", 20, new BigDecimal("1"), NOW, true, true);
    }

    private RecommendationDataSnapshot snapshotWithWater(String moisture, Instant measuredAt, double availableLiters) {
        RecommendationDataSnapshot base = snapshot(moisture, measuredAt);
        return new RecommendationDataSnapshot(base.farmId(), base.parcelId(), base.parcelName(), base.areaHectares(),
                base.soilMoisturePercent(), base.soilMeasurementAt(), base.weatherSummary(),
                base.forecastPrecipitationProbabilityPercent(), base.forecastPrecipitationAmountMm(),
                base.weatherRetrievedAt(), base.soilAvailable(), base.weatherAvailable(), base.solarStatus(),
                base.solarCurrentPowerWatts(), base.solarProducedEnergyWh(), base.solarMeasuredAt(),
                "Olive", "ACTIVE", null, "tank-1", availableLiters, NOW);
    }
}
