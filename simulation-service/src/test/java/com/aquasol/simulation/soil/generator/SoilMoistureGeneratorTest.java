package com.aquasol.simulation.soil.generator;

import com.aquasol.simulation.soil.model.SoilMoistureReading;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SoilMoistureGeneratorTest {

    private SoilMoistureGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new SoilMoistureGenerator();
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
        Instant before = Instant.now();
        SoilMoistureReading reading = generator.generate(1L);
        Instant after = Instant.now();

        assertThat(reading.generatedAt()).isBetween(before, after);
    }

    @Test
    void nullParcelIdIsRejected() {
        assertThatThrownBy(() -> generator.generate(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}