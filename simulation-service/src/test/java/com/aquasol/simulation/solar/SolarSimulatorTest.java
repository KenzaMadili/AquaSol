package com.aquasol.simulation.solar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Random;

import org.junit.jupiter.api.Test;

class SolarSimulatorTest {

    // Accelerated (demo) mode: every tick moves simulated time forward by 15 minutes.
    private static final SolarProperties ACCELERATED = new SolarProperties(15, "solar-1", 5_000, 42L, true);
    // Real-time mode (default): one tick per minute, stamped with the real clock.
    private static final SolarProperties REAL_TIME = new SolarProperties(1, "solar-1", 5_000, 42L, false);

    private SolarSimulator simulatorAt(String instant, long seed) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
        return new SolarSimulator(ACCELERATED, clock, new Random(seed));
    }

    @Test
    void producesNoPowerAtNight() {
        SolarReading reading = simulatorAt("2026-11-07T02:00:00Z", 1).current();

        assertEquals(0.0, reading.powerWatts());
        assertEquals(0.0, reading.availableEnergyWh());
    }

    @Test
    void productionIsNearPeakAtSolarNoon() {
        SolarReading reading = simulatorAt("2026-11-07T12:00:00Z", 2).current();

        assertTrue(reading.powerWatts() >= 4_500.0);
        assertTrue(reading.powerWatts() <= ACCELERATED.peakPowerWatts());
    }

    @Test
    void energyMatchesPowerOverConfiguredInterval() {
        SolarReading reading = simulatorAt("2026-11-07T10:00:00Z", 3).current();

        assertEquals(reading.powerWatts() * 15.0 / 60.0,
                reading.availableEnergyWh(), 0.1);
    }

    @Test
    void acceleratedModeAdvancesSimulatedTimeAtEachTick() {
        SolarSimulator simulator = simulatorAt("2026-11-07T10:00:00Z", 4);
        SolarReading previous = simulator.current();
        assertNotNull(previous.timestamp());

        for (int i = 0; i < 100; i++) {
            SolarReading current = simulator.tick();
            assertTrue(current.powerWatts() >= 0.0);
            assertTrue(current.powerWatts() <= ACCELERATED.peakPowerWatts());
            assertTrue(current.availableEnergyWh() >= 0.0);
            assertEquals(previous.timestamp().plusSeconds(15 * 60), current.timestamp());
            previous = current;
        }
    }

    @Test
    void realTimeModeStampsReadingsWithTheRealClock() {
        MovingClock clock = new MovingClock(Instant.parse("2026-11-07T10:00:00Z"));
        SolarSimulator simulator = new SolarSimulator(REAL_TIME, clock, new Random(5));

        clock.advance(Duration.ofMinutes(1));
        SolarReading first = simulator.tick();
        clock.advance(Duration.ofMinutes(1));
        SolarReading second = simulator.tick();

        assertEquals(Instant.parse("2026-11-07T10:01:00Z"), first.timestamp());
        assertEquals(Instant.parse("2026-11-07T10:02:00Z"), second.timestamp());
        // One-minute interval: energy (Wh) = power (W) x 1/60 h.
        assertEquals(second.powerWatts() / 60.0, second.availableEnergyWh(), 0.1);
    }

    @Test
    void sameSeedProducesSameSequence() {
        SolarSimulator first = simulatorAt("2026-11-07T08:00:00Z", 42);
        SolarSimulator second = simulatorAt("2026-11-07T08:00:00Z", 42);

        for (int i = 0; i < 100; i++) {
            assertEquals(first.tick(), second.tick());
        }
    }

    /** Test clock that only moves when the test says so. */
    private static final class MovingClock extends Clock {
        private Instant now;

        MovingClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
