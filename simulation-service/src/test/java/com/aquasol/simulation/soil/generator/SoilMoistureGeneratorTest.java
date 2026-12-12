package com.aquasol.simulation.soil.generator;

import com.aquasol.simulation.soil.model.SoilMoistureReading;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SoilMoistureGeneratorTest {

    private static final Instant START = Instant.parse("2026-11-07T12:00:00Z");

    private MovingClock clock;
    private SoilMoistureGenerator generator;

    @BeforeEach
    void setUp() {
        clock = new MovingClock(START);
        generator = new SoilMoistureGenerator(clock, new Random(42));
    }

    @Test
    void readingIsAssociatedWithRequestedParcel() {
        assertThat(generator.generate(7L).parcelId()).isEqualTo(7L);
    }

    @Test
    void firstValueIsWithinInitialRange() {
        assertThat(generator.generate(1L).moisturePercent()).isBetween(20.0, 35.0);
    }

    @Test
    void nothingChangesWhenNoTimeHasPassed() {
        double first = generator.generate(1L).moisturePercent();

        assertThat(generator.generate(1L).moisturePercent()).isEqualTo(first);
    }

    @Test
    void soilDriesSlowlyInRealTime() {
        double start = generator.generate(1L).moisturePercent();
        double previous = start;

        for (int minute = 0; minute < 600; minute++) { // 10 hours, one measurement per minute
            clock.advance(Duration.ofMinutes(1));
            double current = generator.generate(1L).moisturePercent();
            // one minute never changes the soil by more than a rounding step, unless it rains
            assertThat(current - previous).isGreaterThan(-0.2);
            previous = current;
        }

        // about 0.4 point per hour: roughly 2 to 6 points in 10 hours (rain can only add water)
        assertThat(start - previous).isLessThan(6.0);
    }

    @Test
    void acceleratedSpeedMakesAnHourPassInAMinute() {
        generator.setSpeed(60);
        double start = generator.generate(1L).moisturePercent();

        clock.advance(Duration.ofMinutes(10)); // = 10 simulated hours
        double after = generator.generate(1L).moisturePercent();

        assertThat(after).isNotEqualTo(start);
    }

    @Test
    void moistureRisesWhileTheParcelIsIrrigated() {
        double before = generator.generate(3L).moisturePercent();

        clock.advance(Duration.ofMinutes(10));
        double after = generator.generate(3L, true).moisturePercent();

        // about 60 points per hour: 7 to 13 points in 10 minutes (capped at the maximum)
        assertThat(after).isGreaterThanOrEqualTo(Math.min(before + 7.0, SoilMoistureGenerator.MAX_MOISTURE));
        assertThat(after).isLessThanOrEqualTo(SoilMoistureGenerator.MAX_MOISTURE);
    }

    @Test
    void theParcelGainSentByIrrigationReplacesTheDefaultSpeed() {
        generator.generate(4L);
        double before = generator.generate(4L).moisturePercent();

        clock.advance(Duration.ofHours(1));
        double after = generator.generate(4L, true, 3.0).moisturePercent();

        // 3 points par heure (+/- 30 %) : entre 2,1 et 3,9 points en une heure, et non plus ~60
        assertThat(after - before).isBetween(2.0, 4.0);
    }

    @Test
    void valuesAlwaysStayWithinBounds() {
        generator.setSpeed(180);
        for (int i = 0; i < 5_000; i++) {
            clock.advance(Duration.ofMinutes(1));
            for (long parcelId = 1; parcelId <= 3; parcelId++) {
                assertThat(generator.generate(parcelId, i % 7 == 0).moisturePercent())
                        .isBetween(SoilMoistureGenerator.MIN_MOISTURE, SoilMoistureGenerator.MAX_MOISTURE);
            }
        }
    }

    @Test
    void parcelsEvolveIndependently() {
        generator.generate(1L);
        clock.advance(Duration.ofHours(2));
        generator.generate(1L);

        SoilMoistureReading firstReadingOfParcel2 = generator.generate(2L);

        assertThat(firstReadingOfParcel2.moisturePercent()).isBetween(20.0, 35.0);
    }

    @Test
    void readingHasCurrentTimestamp() {
        assertThat(generator.generate(1L).generatedAt()).isEqualTo(START);
    }

    @Test
    void nullParcelIdIsRejected() {
        assertThatThrownBy(() -> generator.generate(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void speedMustBePositive() {
        assertThatThrownBy(() -> generator.setSpeed(0)).isInstanceOf(IllegalArgumentException.class);
    }

    /** Test clock that only moves when the test says so. */
    private static final class MovingClock extends Clock {
        private Instant now;
        MovingClock(Instant start) { this.now = start; }
        void advance(Duration duration) { now = now.plus(duration); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
