package com.aquasol.irrigation.recommendation.service;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import com.aquasol.irrigation.dto.ScheduleIrrigationRequestDTO;
import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.entity.IrrigationSchedule;
import com.aquasol.irrigation.recommendation.dto.*;
import com.aquasol.irrigation.recommendation.engine.RecommendationEngine;
import com.aquasol.irrigation.recommendation.entity.IrrigationRecommendation;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;
import com.aquasol.irrigation.recommendation.repository.RecommendationRepository;
import com.aquasol.irrigation.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {
    private static final Instant NOW = Instant.parse("2030-01-01T12:00:00Z");
    private static final String AUTH = "Bearer test-token";

    @Mock RecommendationRepository repository;
    @Mock FarmServiceClient farmClient;
    @Mock SimulationServiceClient simulationClient;
    @Mock WeatherServiceClient weatherClient;
    @Mock IrrigationService irrigationService;
    @Mock IrrigationScheduleService scheduleService;
    @Mock WaterServiceClient waterClient;
    private RecommendationPolicyProperties policy;
    private RecommendationService service;

    @BeforeEach
    void setUp() {
        policy = new RecommendationPolicyProperties();
        policy.setSoilMoistureThresholdPercent(new BigDecimal("30"));
        policy.setMillimetersPerMoistureDeficitPoint(new BigDecimal("1"));
        policy.setPumpFlowLitersPerMinute(new BigDecimal("10"));
        lenient().when(waterClient.getAvailability(1L, AUTH)).thenReturn(Optional.of(
                new WaterServiceClient.WaterAvailabilityInfo("tank-1", NOW.minusSeconds(10), 60000.0, 1000.0)));
        service = new RecommendationService(repository, farmClient, simulationClient, weatherClient,
                new RecommendationEngine(), policy, irrigationService, scheduleService, waterClient,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void generatesPersistsAndReturnsSnapshotBasedOnServiceContracts() {
        when(farmClient.findOwnedParcel(2L, AUTH)).thenReturn(parcel());
        when(simulationClient.getSoilMoisture(2L)).thenReturn(new SimulationServiceClient.SoilMoistureInfo(2L, 20.0, NOW.minusSeconds(60)));
        when(weatherClient.getForecast(1L, AUTH)).thenReturn(Optional.of(forecast()));
        when(repository.save(any())).thenAnswer(invocation -> {
            IrrigationRecommendation saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 42L);
            return saved;
        });

        RecommendationResponse response = service.generate(new GenerateRecommendationRequest(2L), 7L, AUTH);

        assertThat(response.id()).isEqualTo(42L);
        assertThat(response.farmId()).isEqualTo(1L);
        assertThat(response.parcelName()).isEqualTo("Nord");
        assertThat(response.irrigationNeeded()).isTrue();
        assertThat(response.suggestedWaterVolumeLiters()).isEqualTo(50000.0);
        assertThat(response.suggestedDurationMinutes()).isEqualTo(5000);
        assertThat(response.weatherSummary()).contains("Nuageux", "20 %", "1.0 mm");
        ArgumentCaptor<IrrigationRecommendation> saved = ArgumentCaptor.forClass(IrrigationRecommendation.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(7L);
        assertThat(saved.getValue().getStatus()).isEqualTo(RecommendationStatus.READY);
    }

    @Test
    void persistsAnExplicitInsufficientDataResultWhenNoSoilReadingExists() {
        when(farmClient.findOwnedParcel(2L, AUTH)).thenReturn(parcel());
        when(simulationClient.getSoilMoisture(2L)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));
        when(weatherClient.getForecast(1L, AUTH)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        RecommendationResponse response = service.generate(new GenerateRecommendationRequest(2L), 7L, AUTH);

        assertThat(response.status()).isEqualTo(RecommendationStatus.INSUFFICIENT_DATA);
        assertThat(response.reason()).contains("mesure d'humidité");
        assertThat(response.irrigationNeeded()).isFalse();
    }

    @Test
    void returnsClearErrorWhenSoilServiceIsUnavailable() {
        when(farmClient.findOwnedParcel(2L, AUTH)).thenReturn(parcel());
        when(simulationClient.getSoilMoisture(2L)).thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> service.generate(new GenerateRecommendationRequest(2L), 7L, AUTH))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        verify(repository, never()).save(any());
    }

    @Test
    void returnsNotFoundForParcelOutsideAuthenticatedFarms() {
        when(farmClient.findOwnedParcel(99L, AUTH)).thenReturn(null);
        assertThatThrownBy(() -> service.generate(new GenerateRecommendationRequest(99L), 7L, AUTH))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(simulationClient, weatherClient, repository);
    }

    @Test
    void appliesOnlyAfterConfirmationAndLinksImmediateIrrigation() {
        IrrigationRecommendation recommendation = recommendation();
        when(repository.findByIdAndUserIdForUpdate(10L, 7L)).thenReturn(Optional.of(recommendation));
        when(irrigationService.startIrrigation(1L, 2L, 7L, AUTH, 5000)).thenReturn(new Irrigation(1L, 2L, 7L, 5000));

        ApplyRecommendationResponse response = service.apply(10L,
                new ApplyRecommendationRequest(ExecutionMode.IMMEDIATE, true, null), 7L, AUTH);

        assertThat(response.status()).isEqualTo(RecommendationStatus.APPLIED);
        assertThat(response.executionMode()).isEqualTo(ExecutionMode.IMMEDIATE);
        verify(irrigationService).startIrrigation(1L, 2L, 7L, AUTH, 5000);
        verify(repository).save(recommendation);
    }

    @Test
    void schedulesRecommendationThroughExistingScheduleService() {
        IrrigationRecommendation recommendation = recommendation();
        Instant scheduledAt = NOW.plusSeconds(3600);
        when(repository.findByIdAndUserIdForUpdate(10L, 7L)).thenReturn(Optional.of(recommendation));
        when(scheduleService.createSchedule(any(), eq(7L), eq(AUTH)))
                .thenAnswer(invocation -> {
                    IrrigationSchedule schedule = new IrrigationSchedule(1L, 2L, 7L, scheduledAt, 5000);
                    ReflectionTestUtils.setField(schedule, "id", 23L);
                    return schedule;
                });

        ApplyRecommendationResponse response = service.apply(10L,
                new ApplyRecommendationRequest(ExecutionMode.SCHEDULED, true, scheduledAt), 7L, AUTH);

        assertThat(response.status()).isEqualTo(RecommendationStatus.SCHEDULED);
        assertThat(response.scheduleId()).isEqualTo(23L);
        ArgumentCaptor<ScheduleIrrigationRequestDTO> request = ArgumentCaptor.forClass(ScheduleIrrigationRequestDTO.class);
        verify(scheduleService).createSchedule(request.capture(), eq(7L), eq(AUTH));
        assertThat(request.getValue().durationMinutes()).isEqualTo(5000);
    }

    @Test
    void refusesRepeatedApplication() {
        IrrigationRecommendation recommendation = recommendation();
        recommendation.markApplied("IMMEDIATE", 11L, null, NOW);
        when(repository.findByIdAndUserIdForUpdate(10L, 7L)).thenReturn(Optional.of(recommendation));
        assertThatThrownBy(() -> service.apply(10L,
                new ApplyRecommendationRequest(ExecutionMode.IMMEDIATE, true, null), 7L, AUTH))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        verifyNoInteractions(irrigationService, scheduleService);
    }

    @Test
    void rejectsApplicationWithoutExplicitConfirmation() {
        assertThatThrownBy(() -> service.apply(10L,
                new ApplyRecommendationRequest(ExecutionMode.IMMEDIATE, false, null), 7L, AUTH))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(repository, farmClient, irrigationService, scheduleService);
    }

    @Test
    void refusesApplicationWhenFreshWaterAvailabilityIsBelowTheSuggestion() {
        IrrigationRecommendation recommendation = recommendation();
        when(repository.findByIdAndUserIdForUpdate(10L, 7L)).thenReturn(Optional.of(recommendation));
        when(waterClient.getAvailability(1L, AUTH)).thenReturn(Optional.of(
                new WaterServiceClient.WaterAvailabilityInfo("tank-1", NOW.minusSeconds(30), 49999.0, 1000.0)));

        assertThatThrownBy(() -> service.apply(10L,
                new ApplyRecommendationRequest(ExecutionMode.IMMEDIATE, true, null), 7L, AUTH))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        verifyNoInteractions(irrigationService, scheduleService);
    }

    @Test
    void detailLookupIsScopedToUserAndRechecksFarmOwnership() {
        IrrigationRecommendation recommendation = recommendation();
        ReflectionTestUtils.setField(recommendation, "id", 10L);
        when(repository.findByIdAndUserId(10L, 7L)).thenReturn(Optional.of(recommendation));
        assertThat(service.getDetails(10L, 7L, AUTH).id()).isEqualTo(10L);
        verify(farmClient).verifyParcelOwnership(1L, 2L, AUTH);
    }

    private FarmServiceClient.ParcelInfo parcel() {
        return new FarmServiceClient.ParcelInfo(2L, 1L, "Nord", "Marrakech", new BigDecimal("0.5"));
    }

    private WeatherServiceClient.WeatherForecastInfo forecast() {
        return new WeatherServiceClient.WeatherForecastInfo(1L, "Marrakech", NOW.minusSeconds(10), "test", NOW.plusSeconds(3600),
                List.of(new WeatherServiceClient.ForecastItem(NOW.plusSeconds(600), 25, 20, 1.0, 2.0, "Nuageux")));
    }

    private IrrigationRecommendation recommendation() {
        RecommendationDataSnapshot snapshot = new RecommendationDataSnapshot(1L, 2L, "Nord", new BigDecimal("0.5"),
                new BigDecimal("20"), NOW.minusSeconds(60), "Nuageux", 20, BigDecimal.ONE,
                NOW.minusSeconds(10), true, true, "UNAVAILABLE", null, null, null,
                "Culture test", "ACTIVE", null, "tank-1", 60000.0, NOW.minusSeconds(10));
        RecommendationEngine.Decision decision = new RecommendationEngine().evaluate(snapshot, policy, NOW);
        IrrigationRecommendation recommendation = new IrrigationRecommendation(7L, snapshot, decision, NOW);
        ReflectionTestUtils.setField(recommendation, "id", 10L);
        return recommendation;
    }
}
