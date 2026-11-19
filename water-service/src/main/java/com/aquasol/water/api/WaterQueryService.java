package com.aquasol.water.api;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lecture des donnees d'eau. Les "temps" sont ceux des mesures (donc de la simulation), pas l'horloge reelle. */
@Service
@Transactional(readOnly = true)
public class WaterQueryService {

    public static final int DEFAULT_LIMIT = 100;
    public static final int MAX_LIMIT = 1000;
    private static final Duration DEFAULT_WINDOW = Duration.ofHours(24);
    private static final int MAX_ROWS_FOR_CONSUMPTION = 5000;

    private final WaterMeasurementRepository repository;
    private final double criticalLevelPercent;

    public WaterQueryService(WaterMeasurementRepository repository,
                             @Value("${water.critical-level-percent:20}") double criticalLevelPercent) {
        this.repository = repository;
        this.criticalLevelPercent = criticalLevelPercent;
    }

    /** AQUA-19 */
    public WaterLevelResponse level(String tankId) {
        return WaterLevelResponse.from(latest(tankId), criticalLevelPercent);
    }

    /** AQUA-20 */
    public WaterAvailabilityResponse availability(String tankId) {
        WaterMeasurement latest = latest(tankId);
        Instant windowStart = latest.getRecordedAt().minus(DEFAULT_WINDOW);
        List<WaterMeasurement> window = repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                latest.getTankId(), windowStart, latest.getRecordedAt(), PageRequest.of(0, MAX_ROWS_FOR_CONSUMPTION));
        return new WaterAvailabilityResponse(latest.getTankId(), latest.getRecordedAt(),
                latest.getAvailableLiters(), latest.getConsumptionLitersPerHour(),
                consumedLiters(window), windowStart);
    }

    /** AQUA-21 : par defaut les 24 h qui precedent la derniere mesure, 100 points au plus. */
    public WaterHistoryResponse history(String tankId, Instant from, Instant to, Integer limit) {
        int max = limit == null ? DEFAULT_LIMIT : limit;
        if (max < 1 || max > MAX_LIMIT) {
            throw new InvalidRequestException("limit doit etre compris entre 1 et " + MAX_LIMIT);
        }
        WaterMeasurement latest = latest(tankId);
        Instant end = to != null ? to : latest.getRecordedAt();
        Instant start = from != null ? from : end.minus(DEFAULT_WINDOW);
        if (start.isAfter(end)) {
            throw new InvalidRequestException("from doit etre anterieur ou egal a to");
        }
        List<WaterMeasurement> rows = new ArrayList<>(repository
                .findByTankIdAndRecordedAtBetweenOrderByRecordedAtDesc(latest.getTankId(), start, end,
                        PageRequest.of(0, max)));
        Collections.reverse(rows); // ordre chronologique
        List<WaterPoint> points = rows.stream().map(WaterPoint::from).toList();
        return new WaterHistoryResponse(latest.getTankId(), start, end, points.size(), points);
    }

    private WaterMeasurement latest(String tankId) {
        if (tankId == null || tankId.isBlank()) {
            return repository.findFirstByOrderByRecordedAtDesc()
                    .orElseThrow(() -> new NoWaterDataException("Aucune mesure d'eau disponible pour le moment"));
        }
        return repository.findFirstByTankIdOrderByRecordedAtDesc(tankId.trim())
                .orElseThrow(() -> new NoWaterDataException("Aucune mesure pour le reservoir : " + tankId));
    }

    /** Integrale du debit (methode des trapezes) entre mesures consecutives, en litres. */
    static double consumedLiters(List<WaterMeasurement> ascending) {
        double total = 0;
        for (int i = 1; i < ascending.size(); i++) {
            WaterMeasurement a = ascending.get(i - 1);
            WaterMeasurement b = ascending.get(i);
            double hours = Duration.between(a.getRecordedAt(), b.getRecordedAt()).toMillis() / 3_600_000.0;
            total += (a.getConsumptionLitersPerHour() + b.getConsumptionLitersPerHour()) / 2.0 * hours;
        }
        return total;
    }
}
