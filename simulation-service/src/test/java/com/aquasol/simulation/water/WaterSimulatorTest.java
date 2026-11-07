package com.aquasol.simulation.water;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

import org.junit.jupiter.api.Test;

class WaterSimulatorTest {

    private static final Instant NOW = Instant.parse("2026-11-04T10:15:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static WaterProperties props(double initialLevel) {
        return new WaterProperties("tank-1", 10_000, initialLevel, 10, 15, 120, 600, 30, 80);
    }

    private static WaterSimulator simulator(double initialLevel, long seed) {
        return new WaterSimulator(props(initialLevel), CLOCK, new Random(seed));
    }

    @Test
    void levelStaysWithinBoundsOver10000Ticks() {
        WaterSimulator sim = simulator(6500, 1);
        for (int i = 0; i < 10_000; i++) {
            WaterReading r = sim.tick();
            assertTrue(r.levelLiters() >= 0 && r.levelLiters() <= r.capacityLiters(),
                    "niveau hors bornes au tick " + i + " : " + r.levelLiters());
        }
    }

    @Test
    void percentAndAvailableFormulasAreCorrect() {
        WaterSimulator sim = simulator(6500, 2);
        for (int i = 0; i < 500; i++) {
            WaterReading r = sim.tick();
            assertEquals(r.levelLiters() / r.capacityLiters() * 100.0, r.levelPercent(), 0.1);
            assertEquals(Math.max(0, r.levelLiters() - 1000.0), r.availableLiters(), 0.11);
        }
    }

    @Test
    void consumptionIsNeverNegative() {
        WaterSimulator sim = simulator(6500, 3);
        for (int i = 0; i < 1_000; i++) {
            assertTrue(sim.tick().consumptionLitersPerHour() >= 0);
        }
    }

    @Test
    void timestampIsPresentAndComesFromClock() {
        WaterReading r = simulator(6500, 4).tick();
        assertNotNull(r.timestamp());
        assertEquals(NOW, r.timestamp());
    }

    @Test
    void currentIsAvailableBeforeFirstTick() {
        WaterReading r = simulator(6500, 5).current();
        assertNotNull(r);
        assertEquals(6500.0, r.levelLiters());
        assertEquals(0.0, r.consumptionLitersPerHour());
    }

    @Test
    void pumpRefillsTankWhenLevelIsLow() {
        WaterSimulator sim = simulator(1000, 6); // 10 % : sous le seuil de demarrage de la pompe
        double max = 0;
        for (int i = 0; i < 100; i++) {
            max = Math.max(max, sim.tick().levelLiters());
        }
        assertTrue(max > 5000, "la pompe aurait du remonter le niveau, max=" + max);
    }

    @Test
    void sameSeedGivesSameSequence() {
        WaterSimulator a = simulator(6500, 42);
        WaterSimulator b = simulator(6500, 42);
        for (int i = 0; i < 100; i++) {
            assertEquals(a.tick(), b.tick());
        }
    }
}
