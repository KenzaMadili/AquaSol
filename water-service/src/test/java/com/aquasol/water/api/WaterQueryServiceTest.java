package com.aquasol.water.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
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
import org.springframework.data.domain.PageRequest;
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
    void historyReturnsAllPointsInChronologicalOrderWhenUnderLimit() {
        WaterMeasurement latest = m("2026-11-12T08:45:00Z", 400);
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(latest));
        when(repository.countByTankIdAndRecordedAtBetween(eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt())))
                .thenReturn(2L);
        when(repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt()), any(Pageable.class)))
                .thenReturn(List.of(m("2026-11-12T08:30:00Z", 300), latest));

        WaterHistoryResponse response = service.history(null, null, null, 2);

        assertThat(response.count()).isEqualTo(2);
        assertThat(response.totalInPeriod()).isEqualTo(2);
        assertThat(response.sampled()).isFalse();
        assertThat(response.points().get(0).timestamp()).isEqualTo(Instant.parse("2026-11-12T08:30:00Z"));
        assertThat(response.points().get(1).timestamp()).isEqualTo(Instant.parse("2026-11-12T08:45:00Z"));
    }

    @Test
    void historySpreadsPointsOverWholePeriodWhenOverLimit() {
        List<WaterMeasurement> ten = series(10, 600); // une mesure toutes les 10 min
        WaterMeasurement latest = ten.get(9);
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(latest));
        when(repository.countByTankIdAndRecordedAtBetween(eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt())))
                .thenReturn(10L);
        when(repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt()), any(Pageable.class)))
                .thenReturn(ten);

        WaterHistoryResponse response = service.history(null, null, null, 4);

        // indices 0, 3, 6, 9 : premier et dernier inclus, le reste reparti regulierement
        assertThat(response.count()).isEqualTo(4);
        assertThat(response.totalInPeriod()).isEqualTo(10);
        assertThat(response.sampled()).isTrue();
        assertThat(response.points()).extracting(WaterPoint::timestamp).containsExactly(
                ten.get(0).getRecordedAt(), ten.get(3).getRecordedAt(),
                ten.get(6).getRecordedAt(), ten.get(9).getRecordedAt());
    }

    @Test
    void historyWithLimitOneReturnsTheMostRecentPoint() {
        List<WaterMeasurement> ten = series(10, 600);
        WaterMeasurement latest = ten.get(9);
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(latest));
        when(repository.countByTankIdAndRecordedAtBetween(eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt())))
                .thenReturn(10L);
        when(repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt()), any(Pageable.class)))
                .thenReturn(ten);

        WaterHistoryResponse response = service.history(null, null, null, 1);

        assertThat(response.points()).extracting(WaterPoint::timestamp).containsExactly(latest.getRecordedAt());
    }

    @Test
    void pickedIndexesAreStrictlyIncreasingAndCoverFirstAndLast() {
        long total = 17_280; // 24 h a une mesure toutes les 5 s
        int max = 1000;
        long previous = -1;
        for (int k = 0; k < max; k++) {
            long index = WaterQueryService.pickedIndex(k, max, total);
            assertThat(index).isGreaterThan(previous);
            previous = index;
        }
        assertThat(WaterQueryService.pickedIndex(0, max, total)).isZero();
        assertThat(WaterQueryService.pickedIndex(max - 1, max, total)).isEqualTo(total - 1);
    }

    @Test
    void availabilityCountsEveryMeasurementOfTheWindowAcrossPages() {
        // 3 000 mesures (une toutes les 5 s, 360 L/h) : 2 pages de lecture (2 000 + 1 000)
        List<WaterMeasurement> all = series(3000, 5);
        WaterMeasurement latest = all.get(2999);
        when(repository.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(latest));
        when(repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt()), eq(PageRequest.of(0, 2000))))
                .thenReturn(all.subList(0, 2000));
        when(repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                eq("tank-1"), any(Instant.class), eq(latest.getRecordedAt()), eq(PageRequest.of(1, 2000))))
                .thenReturn(all.subList(2000, 3000));

        WaterAvailabilityResponse response = service.availability(null);

        // 2 999 intervalles de 5 s a 360 L/h = 0,5 L chacun (aucun intervalle perdu entre les deux pages)
        assertThat(response.consumedLitersLast24h()).isCloseTo(1499.5, within(1e-6));
    }

    /** {@code count} mesures espacees de {@code stepSeconds}, debit constant de 360 L/h. */
    private static List<WaterMeasurement> series(int count, int stepSeconds) {
        Instant start = Instant.parse("2026-11-12T00:00:00Z");
        List<WaterMeasurement> rows = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            rows.add(new WaterMeasurement("tank-1", start.plusSeconds((long) i * stepSeconds), 1000, 500, 50, 400, 360));
        }
        return rows;
    }
}
