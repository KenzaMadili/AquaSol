package com.aquasol.simulation.soil.generator;

import com.aquasol.simulation.soil.model.SoilMoistureReading;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates realistic soil moisture values per parcel, always within [MIN_MOISTURE, MAX_MOISTURE].
 *
 * Every change is proportional to the time elapsed since the parcel's previous measurement,
 * so the result does not depend on how often measurements are taken:
 * - drying (evaporation): about {@code dryingPercentPerHour} points per hour;
 * - irrigation running on the parcel: about {@code irrigationGainPercentPerHour} points per hour;
 * - rain: rare random events, about {@code rainEventsPerHour} per hour.
 * {@code speed} multiplies the elapsed time for an accelerated demo (1 = real time, 180 = 15 min every 5 s).
 */
@Component
public class SoilMoistureGenerator {

    public static final double MIN_MOISTURE = 5.0;
    public static final double MAX_MOISTURE = 50.0;

    private static final double INITIAL_MIN = 20.0;
    private static final double INITIAL_MAX = 35.0;

    /** Last moisture value of each parcel (parcelId -> moisture). */
    private final Map<Long, Double> currentMoisture = new ConcurrentHashMap<>();
    /** Time of the last measurement of each parcel. */
    private final Map<Long, Instant> lastMeasuredAt = new ConcurrentHashMap<>();
    private final Clock clock;
    private final Random random;

    @Value("${simulation.soil.drying-percent-per-hour:0.4}")
    private double dryingPercentPerHour = 0.4;

    @Value("${simulation.soil.irrigation-gain-percent-per-hour:60}")
    private double irrigationGainPercentPerHour = 60;

    @Value("${simulation.soil.rain-events-per-hour:0.01}")
    private double rainEventsPerHour = 0.01;

    @Value("${simulation.soil.speed:1}")
    private double speed = 1;

    public SoilMoistureGenerator(Clock clock, Random random) {
        this.clock = clock;
        this.random = random;
    }

    /** Test and configuration seam: time multiplier (1 = real time). */
    public void setSpeed(double speed) {
        if (!(speed > 0)) {
            throw new IllegalArgumentException("speed must be positive");
        }
        this.speed = speed;
    }

    public SoilMoistureReading generate(Long parcelId) {
        return generate(parcelId, false);
    }

    /**
     * @param irrigating true while an irrigation is running on this parcel:
     *                   moisture then rises instead of drying.
     */
    public SoilMoistureReading generate(Long parcelId, boolean irrigating) {
        return generate(parcelId, irrigating, null);
    }

    /**
     * @param gainOverride remontee propre a cet arrosage (surface et culture de la parcelle),
     *                     ou null pour la vitesse par defaut.
     */
    public synchronized SoilMoistureReading generate(Long parcelId, boolean irrigating, Double gainOverride) {
        if (parcelId == null) {
            throw new IllegalArgumentException("parcelId must not be null");
        }
        Instant now = clock.instant();
        Instant previousAt = lastMeasuredAt.put(parcelId, now);
        double hours = previousAt == null ? 0
                : Math.max(0, Duration.between(previousAt, now).toMillis() / 3_600_000d) * speed;

        double moisture = currentMoisture.compute(parcelId,
                (id, previous) -> previous == null ? initialValue()
                        : nextValue(previous, hours, irrigating, gainOverride));

        return new SoilMoistureReading(parcelId, roundToOneDecimal(moisture), now);
    }

    private double initialValue() {
        return INITIAL_MIN + random.nextDouble() * (INITIAL_MAX - INITIAL_MIN);
    }

    private double nextValue(double previous, double hours, boolean irrigating, Double gainOverride) {
        if (hours <= 0) {
            return previous; // no time has passed: nothing has changed
        }
        double variation = 0.7 + random.nextDouble() * 0.6; // +/- 30 % around the nominal rate
        if (irrigating) {
            // Water reaches the roots while the pump runs
            double gain = gainOverride != null && gainOverride > 0 ? gainOverride : irrigationGainPercentPerHour;
            return clamp(previous + gain * hours * variation);
        }
        double change = -dryingPercentPerHour * hours * variation;
        // Rain: probability of at least one shower during the elapsed time
        if (random.nextDouble() < 1 - Math.exp(-rainEventsPerHour * hours)) {
            change += 5.0 + random.nextDouble() * 10.0;
        }
        return clamp(previous + change);
    }

    private double clamp(double value) {
        return Math.max(MIN_MOISTURE, Math.min(MAX_MOISTURE, value));
    }

    private double roundToOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
