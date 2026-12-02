package com.aquasol.simulation.soil.generator;

import com.aquasol.simulation.soil.model.SoilMoistureReading;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SoilMoistureGeneratorTest {

    private static final Instant FIXED_TIME = Instant.parse("2026-11-07T12:00:00Z");

    private SoilMoistureGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new SoilMoistureGenerator(
                Clock.fixed(FIXED_TIME, ZoneOffset.UTC), new Random(42));
    }

    @Test
    void readingIsAssociatedWithRequestedParcel() {
        SoilMoistureReading reading = generator.generate(7L);

        assertThat(reading.parcelId()).isEqualTo(7L);
    }

    @Test
    void firstValueIsWithinInitialRange() {
        SoilMoistureReading reading = generator.generate(1L);

        assertThat(reading.moisturePercent()).isBetween(20.0, 35.0);
    }

    @Test
    void valuesAlwaysStayWithinBounds() {
        for (int i = 0; i < 10_000; i++) {
            for (long parcelId = 1; parcelId <= 3; parcelId++) {
                double moisture = generator.generate(parcelId).moisturePercent();

                assertThat(moisture).isBetween(
                        SoilMoistureGenerator.MIN_MOISTURE,
                        SoilMoistureGenerator.MAX_MOISTURE);
            }
        }
    }

    @Test
    void moistureNeverDropsAbruptly() {
        double previous = generator.generate(1L).moisturePercent();

        for (int i = 0; i < 10_000; i++) {
            double current = generator.generate(1L).moisturePercent();

            // Max drying per step is 0.8 + 0.3 noise, plus 0.1 for rounding
            assertThat(current - previous).isGreaterThanOrEqualTo(-1.2);
            previous = current;
        }
    }

    @Test
    void parcelsEvolveIndependently() {
        generator.generate(1L);
        generator.generate(1L);
        generator.generate(1L);

        SoilMoistureReading firstReadingOfParcel2 = generator.generate(2L);

        // Parcel 2 has never been seen, so it starts from the initial range
        assertThat(firstReadingOfParcel2.moisturePercent()).isBetween(20.0, 35.0);
    }

    @Test
    void readingHasCurrentTimestamp() {
        SoilMoistureReading reading = generator.generate(1L);

        assertThat(reading.generatedAt()).isEqualTo(FIXED_TIME);
    }

    @Test
    void nullParcelIdIsRejected() {
        assertThatThrownBy(() -> generator.generate(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test
    void moistureRisesWhileTheParcelIsIrrigated() {
        double before = generator.generate(3L).moisturePercent();

        double after = before;
        for (int i = 0; i < 3; i++) {
            after = generator.generate(3L, true).moisturePercent();
        }

        assertThat(after).isGreaterThanOrEqualTo(Math.min(before + 6.0, SoilMoistureGenerator.MAX_MOISTURE));
        assertThat(after).isLessThanOrEqualTo(SoilMoistureGenerator.MAX_MOISTURE);
    }
}
