package com.aquasol.simulation.soil.generator;

import com.aquasol.simulation.soil.model.SoilMoistureReading;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates realistic soil moisture values per parcel.
 * Each value evolves from the previous one (drying, occasional rewetting)
 * and always stays within [MIN_MOISTURE, MAX_MOISTURE].
 * This is simulated data on an accelerated time scale for demonstration.
 */
@Component
public class SoilMoistureGenerator {

    public static final double MIN_MOISTURE = 5.0;
    public static final double MAX_MOISTURE = 50.0;

    private static final double INITIAL_MIN = 20.0;
    private static final double INITIAL_MAX = 35.0;
    private static final double REWETTING_PROBABILITY = 0.05;

    /** Last moisture value of each parcel (parcelId -> moisture). */
    private final Map<Long, Double> currentMoisture = new ConcurrentHashMap<>();
    private final Clock clock;
    private final Random random;

    public SoilMoistureGenerator(Clock clock, Random random) {
        this.clock = clock;
        this.random = random;
    }

    public SoilMoistureReading generate(Long parcelId) {
        return generate(parcelId, false);
    }

    /**
     * @param irrigating true while an irrigation is running on this parcel:
     *                   moisture then rises at every measurement instead of drying.
     */
    public synchronized SoilMoistureReading generate(Long parcelId, boolean irrigating) {
        if (parcelId == null) {
            throw new IllegalArgumentException("parcelId must not be null");
        }

        double moisture = currentMoisture.compute(parcelId,
                (id, previous) -> previous == null ? initialValue()
                        : irrigating ? irrigatedValue(previous) : nextValue(previous));

        return new SoilMoistureReading(parcelId, roundToOneDecimal(moisture), clock.instant());
    }

    private double initialValue() {
        return INITIAL_MIN + random.nextDouble() * (INITIAL_MAX - INITIAL_MIN);
    }

    private double irrigatedValue(double previous) {
        // Water reaches the roots: +2 to +4 points per measurement while the pump runs
        return clamp(previous + 2.0 + random.nextDouble() * 2.0);
    }

    private double nextValue(double previous) {
        double change;

        if (random.nextDouble() < REWETTING_PROBABILITY) {
            // Rain (real irrigations are handled by irrigatedValue)
            change = 5.0 + random.nextDouble() * 10.0;
        } else {
            // Evaporation plus small sensor noise
            change = -(0.2 + random.nextDouble() * 0.6)
                    + (random.nextDouble() * 0.6 - 0.3);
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
