package com.aquasol.water.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class WaterQueryServiceTest {

    @Mock
    private WaterMeasurementRepository repository;
    private WaterQueryService service;

    @BeforeEach
    void setUp() {
        service = new WaterQueryService(repository, 20);
    }

    private static WaterMeasurement m(String time, double rate) {
        return new WaterMeasurement("tank-1", Instant.parse(time), 1000, 500, 50, 400, rate);
    }

    @Test
    void levelThrowsWhenNoData() {
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.level(null)).isInstanceOf(NoWaterDataException.class);
    }

    @Test
    void levelThrowsForUnknownTank() {
        when(repository.findFirstByTankIdOrderByRecordedAtDesc("inconnu")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.level("inconnu")).isInstanceOf(NoWaterDataException.class);
    }

    @Test
    void levelReturnsLatestMeasurement() {
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(m("2026-11-12T08:45:00Z", 10)));

        WaterLevelResponse response = service.level(" ");

        assertThat(response.tankId()).isEqualTo("tank-1");
        assertThat(response.levelLiters()).isEqualTo(500);
        assertThat(response.levelPercent()).isEqualTo(50);
        assertThat(response.criticalLevelPercent()).isEqualTo(20);
        assertThat(response.belowCriticalLevel()).isFalse();
    }

    @Test
    void levelIsFlaggedWhenBelowCriticalThreshold() {
        WaterMeasurement low = new WaterMeasurement("tank-1", Instant.parse("2026-11-12T08:45:00Z"), 1000, 150, 15, 100, 10);
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(low));

        WaterLevelResponse response = service.level(null);

        assertThat(response.criticalLevelPercent()).isEqualTo(20);
        assertThat(response.belowCriticalLevel()).isTrue();
    }

    @Test
    void levelExactlyAtThresholdIsNotBelow() {
        WaterMeasurement atLimit = new WaterMeasurement("tank-1", Instant.parse("2026-11-12T08:45:00Z"), 1000, 200, 20, 150, 10);
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(atLimit));

        assertThat(service.level(null).belowCriticalLevel()).isFalse();
    }

    @Test
    void consumedLitersIntegratesRateWithTrapezoids() {
        List<WaterMeasurement> rows = List.of(
                m("2026-11-12T08:00:00Z", 100),
                m("2026-11-12T08:15:00Z", 200),
                m("2026-11-12T08:30:00Z", 300),
                m("2026-11-12T08:45:00Z", 400));

        // 0,25 h x (150 + 250 + 350)
        assertThat(WaterQueryService.consumedLiters(rows)).isEqualTo(187.5);
    }

    @Test
    void consumedLitersIsZeroWithLessThanTwoPoints() {
        assertThat(WaterQueryService.consumedLiters(List.of())).isZero();
        assertThat(WaterQueryService.consumedLiters(List.of(m("2026-11-12T08:00:00Z", 100)))).isZero();
    }

    @Test
    void availabilityUsesLatestMeasurementAndWindow() {
        WaterMeasurement latest = m("2026-11-12T08:45:00Z", 400);
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(latest));
        when(repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt()), any(Pageable.class)))
                .thenReturn(List.of(m("2026-11-12T08:30:00Z", 300), latest));

        WaterAvailabilityResponse response = service.availability(null);

        assertThat(response.availableLiters()).isEqualTo(400);
        assertThat(response.consumptionLitersPerHour()).isEqualTo(400);
        assertThat(response.consumedLitersLast24h()).isEqualTo(87.5);
        assertThat(response.windowStart()).isEqualTo(Instant.parse("2026-11-11T08:45:00Z"));
    }

    @Test
    void historyRejectsBadLimitAndInvertedPeriod() {
        assertThatThrownBy(() -> service.history(null, null, null, 0)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.history(null, null, null, 1001)).isInstanceOf(InvalidRequestException.class);

        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(m("2026-11-12T08:45:00Z", 1)));
        assertThatThrownBy(() -> service.history(null, Instant.parse("2026-11-12T10:00:00Z"),
                Instant.parse("2026-11-12T09:00:00Z"), null)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void historyReturnsChronologicalOrder() {
        WaterMeasurement latest = m("2026-11-12T08:45:00Z", 400);
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(latest));
        when(repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtDesc(
                eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt()), any(Pageable.class)))
                .thenReturn(List.of(latest, m("2026-11-12T08:30:00Z", 300)));

        WaterHistoryResponse response = service.history(null, null, null, 2);

        assertThat(response.count()).isEqualTo(2);
        assertThat(response.points().get(0).timestamp()).isEqualTo(Instant.parse("2026-11-12T08:30:00Z"));
        assertThat(response.points().get(1).timestamp()).isEqualTo(Instant.parse("2026-11-12T08:45:00Z"));
    }
}
