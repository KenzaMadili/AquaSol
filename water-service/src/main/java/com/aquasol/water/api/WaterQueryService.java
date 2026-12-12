package com.aquasol.water.api;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.reservoir.WaterReservoir;
import com.aquasol.water.reservoir.WaterReservoirRepository;
import org.springframework.beans.factory.annotation.Autowired;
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
    /** Taille des pages lues en base : la periode est parcourue page par page, sans limite sur son nombre de mesures. */
    private static final int PAGE_SIZE = 2000;

    private final WaterMeasurementRepository repository;
    private final WaterReservoirRepository reservoirs;
    private final double criticalLevelPercent;

    @Autowired
    public WaterQueryService(WaterMeasurementRepository repository, WaterReservoirRepository reservoirs,
                             @Value("${water.critical-level-percent:30}") double criticalLevelPercent) {
        this.repository = repository;
        this.reservoirs = reservoirs;
        this.criticalLevelPercent = criticalLevelPercent;
    }

    /** Compatibility constructor for isolated query-service unit tests. */
    public WaterQueryService(WaterMeasurementRepository repository, double criticalLevelPercent) {
        this(repository, null, criticalLevelPercent);
    }

    /** AQUA-19 */
    public WaterLevelResponse level(String tankId) {
        WaterMeasurement latest = latest(tankId);
        return WaterLevelResponse.from(latest, criticalLevelPercent, safetyReserve(latest), configuredCapacity(latest));
    }

    /** AQUA-20 */
    public WaterAvailabilityResponse availability(String tankId) {
        WaterMeasurement latest = latest(tankId);
        Instant windowStart = latest.getRecordedAt().minus(DEFAULT_WINDOW);
        Consumption consumption = new Consumption();
        forEachInPeriod(latest.getTankId(), windowStart, latest.getRecordedAt(), consumption::add);
        return new WaterAvailabilityResponse(latest.getTankId(), latest.getRecordedAt(),
                Math.max(0, latest.getLevelLiters() - safetyReserve(latest)), latest.getConsumptionLitersPerHour(),
                consumption.total(), windowStart, safetyReserve(latest));
    }

    /**
     * AQUA-21 : par defaut les 24 h qui precedent la derniere mesure, 100 points au plus.
     * Au-dela de {@code limit} mesures dans la periode, on renvoie des points repartis regulierement
     * (premier et dernier inclus) plutot que les seuls plus recents.
     */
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
        String tank = latest.getTankId();
        long total = repository.countByTankIdAndRecordedAtBetween(tank, start, end);

        List<WaterPoint> points = new ArrayList<>();
        if (total <= max) {
            forEachInPeriod(tank, start, end, m -> points.add(WaterPoint.from(m, configuredCapacity(m), safetyReserve(m))));
        } else {
            long[] position = {0};
            int[] picked = {0};
            forEachInPeriod(tank, start, end, m -> {
                if (picked[0] < max && position[0] == pickedIndex(picked[0], max, total)) {
                    points.add(WaterPoint.from(m, configuredCapacity(m), safetyReserve(m)));
                    picked[0]++;
                }
                position[0]++;
            });
        }
        return new WaterHistoryResponse(tank, start, end, points.size(), total, total > max, points);
    }

    /** Indice (0 .. total-1) du k-ieme point retenu parmi {@code max} points repartis sur {@code total} mesures. */
    static long pickedIndex(int k, int max, long total) {
        if (max == 1) {
            return total - 1; // un seul point demande : la mesure la plus recente
        }
        return Math.round((double) k * (total - 1) / (max - 1));
    }

    /** Parcourt toutes les mesures de la periode, de la plus ancienne a la plus recente, page par page. */
    private void forEachInPeriod(String tankId, Instant from, Instant to, Consumer<WaterMeasurement> action) {
        int page = 0;
        List<WaterMeasurement> rows;
        do {
            rows = repository.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                    tankId, from, to, PageRequest.of(page++, PAGE_SIZE));
            rows.forEach(action);
        } while (rows.size() == PAGE_SIZE);
    }

    private WaterMeasurement latest(String tankId) {
        if (tankId == null || tankId.isBlank()) {
            return repository.findFirstByOrderByRecordedAtDesc()
                    .orElseThrow(() -> new NoWaterDataException("Aucune mesure d'eau disponible pour le moment"));
        }
        return repository.findFirstByTankIdOrderByRecordedAtDesc(tankId.trim())
                .orElseThrow(() -> new NoWaterDataException("Aucune mesure pour le reservoir : " + tankId));
    }

    /** Reserve comes from the persisted reservoir configuration; legacy tanks use the reported level difference. */
    private double safetyReserve(WaterMeasurement measurement) {
        if (reservoirs != null) {
            WaterReservoir reservoir = reservoirs.findByTankId(measurement.getTankId()).orElse(null);
            if (reservoir != null) {
                return Math.min(measurement.getLevelLiters(), reservoir.getSafetyReserveLiters());
            }
        }
        return Math.max(0, measurement.getLevelLiters() - measurement.getAvailableLiters());
    }

    private double configuredCapacity(WaterMeasurement measurement) {
        if (reservoirs != null) {
            WaterReservoir configured = reservoirs.findByTankId(measurement.getTankId()).orElse(null);
            if (configured != null && configured.getCapacityLiters() > 0) return configured.getCapacityLiters();
        }
        return measurement.getCapacityLiters();
    }

    /** Integrale du debit (methode des trapezes) entre mesures consecutives, en litres. */
    static double consumedLiters(List<WaterMeasurement> ascending) {
        Consumption consumption = new Consumption();
        ascending.forEach(consumption::add);
        return consumption.total();
    }

    /** Cumul de la consommation au fil des mesures (ordre chronologique), sans garder toute la liste en memoire. */
    static final class Consumption {
        private WaterMeasurement previous;
        private double total;

        void add(WaterMeasurement next) {
            if (previous != null) {
                double hours = Duration.between(previous.getRecordedAt(), next.getRecordedAt()).toMillis() / 3_600_000.0;
                total += (previous.getConsumptionLitersPerHour() + next.getConsumptionLitersPerHour()) / 2.0 * hours;
            }
            previous = next;
        }

        double total() {
            return total;
        }
    }
}
