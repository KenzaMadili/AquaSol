package com.aquasol.irrigation.recommendation.repository;

import com.aquasol.irrigation.recommendation.dto.RecommendationDataSnapshot;
import com.aquasol.irrigation.recommendation.engine.RecommendationEngine;
import com.aquasol.irrigation.recommendation.entity.IrrigationRecommendation;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;
import com.aquasol.irrigation.security.AuthenticatedUser;
import com.aquasol.irrigation.security.JwtService;
import com.aquasol.irrigation.service.FarmServiceClient;
import com.aquasol.irrigation.service.SimulationServiceClient;
import com.aquasol.irrigation.service.WeatherServiceClient;
import com.aquasol.irrigation.service.WaterServiceClient;
import com.aquasol.irrigation.service.SolarServiceClient;
import com.aquasol.irrigation.service.ParcelCropServiceClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class RecommendationPostgresIntegrationTest {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("jwt.secret", () -> "test-secret-test-secret-test-secret-123");
        registry.add("aquasol.recommendation.soil-moisture-threshold-percent", () -> "30");
        registry.add("aquasol.recommendation.millimeters-per-moisture-deficit-point", () -> "1");
        registry.add("aquasol.recommendation.pump-flow-liters-per-minute", () -> "10");
    }

    @Autowired RecommendationRepository repository;
    @Autowired MockMvc mvc;
    @MockitoBean JwtService jwtService;
    @MockitoBean FarmServiceClient farmClient;
    @MockitoBean SimulationServiceClient simulationClient;
    @MockitoBean WeatherServiceClient weatherClient;
    @MockitoBean WaterServiceClient waterClient;
    @MockitoBean SolarServiceClient solarClient;
    @MockitoBean ParcelCropServiceClient cropClient;

    @Test
    void recommendationSnapshotSurvivesPostgresRoundTrip() {
        Instant now = Instant.parse("2030-01-01T12:00:00Z");
        RecommendationDataSnapshot facts = new RecommendationDataSnapshot(1L, 2L, "Nord",
                new BigDecimal("0.5"), new BigDecimal("20"), now.minusSeconds(30),
                "Pluie", 80, new BigDecimal("6.2"), now.minusSeconds(5), true, true);
        RecommendationEngine.Decision decision = new RecommendationEngine.Decision(
                true, false, null, null, "Pluie différant l'action.", RecommendationStatus.READY);

        IrrigationRecommendation saved = repository.saveAndFlush(
                new IrrigationRecommendation(7L, facts, decision, now));

        IrrigationRecommendation loaded = repository.findByIdAndUserId(saved.getId(), 7L).orElseThrow();
        assertThat(loaded.getForecastPrecipitationAmountMm()).isEqualByComparingTo("6.2");
        assertThat(loaded.getWeatherSummary()).isEqualTo("Pluie");
        assertThat(repository.findByIdAndUserId(saved.getId(), 8L)).isEmpty();
    }

    @Test
    void generateThenConsultPersistsAndReturnsTheSameRecommendation() throws Exception {
        when(jwtService.parse("tc-farmer-token"))
                .thenReturn(new AuthenticatedUser(7L, "farmer@example.test", "AGRICULTEUR"));
        when(farmClient.findOwnedParcel(2L, "Bearer tc-farmer-token"))
                .thenReturn(new FarmServiceClient.ParcelInfo(2L, 1L, "Nord", "Marrakech", new BigDecimal("0.5")));
        when(simulationClient.getSoilMoisture(2L))
                .thenReturn(new SimulationServiceClient.SoilMoistureInfo(2L, 20.0, Instant.now()));
        when(weatherClient.getForecast(1L, "Bearer tc-farmer-token")).thenReturn(Optional.empty());
        when(waterClient.getAvailability(1L, "Bearer tc-farmer-token")).thenReturn(Optional.of(
                new WaterServiceClient.WaterAvailabilityInfo("tank-1", Instant.now(), 60000.0, 1000.0)));
        when(solarClient.getFarmAvailability(1L, "Bearer tc-farmer-token")).thenReturn(Optional.empty());
        when(cropClient.getParcelCrops(1L, 2L, "Bearer tc-farmer-token")).thenReturn(java.util.List.of());

        String generated = mvc.perform(post("/api/irrigation/recommendations")
                        .header("Authorization", "Bearer tc-farmer-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parcelId\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.irrigationNeeded").value(true))
                .andExpect(jsonPath("$.suggestedWaterVolumeLiters").value(50000.0))
                .andReturn().getResponse().getContentAsString();

        Number recommendationId = com.jayway.jsonpath.JsonPath.parse(generated).read("$.id", Number.class);
        long id = recommendationId.longValue();
        mvc.perform(get("/api/irrigation/recommendations/{id}", id)
                        .header("Authorization", "Bearer tc-farmer-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.parcelId").value(2))
                .andExpect(jsonPath("$.reason").isNotEmpty());
    }
}
