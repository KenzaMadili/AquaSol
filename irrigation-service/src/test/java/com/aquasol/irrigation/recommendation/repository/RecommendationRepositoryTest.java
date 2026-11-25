package com.aquasol.irrigation.recommendation.repository;

import com.aquasol.irrigation.recommendation.dto.RecommendationDataSnapshot;
import com.aquasol.irrigation.recommendation.engine.RecommendationEngine;
import com.aquasol.irrigation.recommendation.entity.IrrigationRecommendation;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class RecommendationRepositoryTest {
    @Autowired RecommendationRepository repository;

    @Test
    void persistsDecisionAndTheDataNeededToExplainItAndScopesQueriesByOwner() {
        Instant now = Instant.parse("2030-01-01T12:00:00Z");
        RecommendationDataSnapshot inputs = new RecommendationDataSnapshot(
                1L, 2L, "Nord", new BigDecimal("0.5"), new BigDecimal("20"), now.minusSeconds(10),
                "Pluie modérée", 60, new BigDecimal("3.4"), now.minusSeconds(5), true, true);
        RecommendationEngine.Decision decision = new RecommendationEngine.Decision(
                true, true, 5, 50.0, "L'humidité est sous le seuil validé.", RecommendationStatus.READY);
        IrrigationRecommendation saved = repository.saveAndFlush(
                new IrrigationRecommendation(7L, inputs, decision, now));

        IrrigationRecommendation reloaded = repository.findByIdAndUserId(saved.getId(), 7L).orElseThrow();
        assertThat(reloaded.getSoilMoisturePercent()).isEqualByComparingTo("20");
        assertThat(reloaded.getWeatherSummary()).isEqualTo("Pluie modérée");
        assertThat(reloaded.getForecastPrecipitationProbabilityPercent()).isEqualTo(60);
        assertThat(reloaded.getReason()).contains("seuil validé");
        assertThat(repository.findByIdAndUserId(saved.getId(), 99L)).isEmpty();
        assertThat(repository.findByUserIdAndParcelIdOrderByGeneratedAtDesc(7L, 2L)).hasSize(1);
        assertThat(repository.findByUserIdOrderByGeneratedAtDesc(99L)).isEmpty();
    }
}
