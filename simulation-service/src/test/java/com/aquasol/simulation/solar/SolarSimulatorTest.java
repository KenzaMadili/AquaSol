package com.aquasol.simulation.solar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

import org.junit.jupiter.api.Test;

class SolarSimulatorTest {

    private static final SolarProperties PROPERTIES = new SolarProperties(15, "solar-1", 5_000, 42L);

    private SolarSimulator simulatorAt(String instant, long seed) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
        return new SolarSimulator(PROPERTIES, clock, new Random(seed));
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
        assertTrue(reading.powerWatts() <= PROPERTIES.peakPowerWatts());
    }

    @Test
    void energyMatchesPowerOverConfiguredInterval() {
        SolarReading reading = simulatorAt("2026-11-07T10:00:00Z", 3).current();

        assertEquals(reading.powerWatts() * 15.0 / 60.0,
                reading.availableEnergyWh(), 0.1);
    }

    @Test
    void valuesRemainBoundedAndTimestampAdvancesWithSimulation() {
        SolarSimulator simulator = simulatorAt("2026-11-07T10:00:00Z", 4);
        SolarReading previous = simulator.current();
        assertNotNull(previous.timestamp());

        for (int i = 0; i < 100; i++) {
            SolarReading current = simulator.tick();
            assertTrue(current.powerWatts() >= 0.0);
            assertTrue(current.powerWatts() <= PROPERTIES.peakPowerWatts());
            assertTrue(current.availableEnergyWh() >= 0.0);
            assertEquals(previous.timestamp().plusSeconds(15 * 60), current.timestamp());
            previous = current;
        }
    }

    @Test
    void sameSeedProducesSameSequence() {
        SolarSimulator first = simulatorAt("2026-11-07T08:00:00Z", 42);
        SolarSimulator second = simulatorAt("2026-11-07T08:00:00Z", 42);

        for (int i = 0; i < 100; i++) {
            assertEquals(first.tick(), second.tick());
        }
    }
}
