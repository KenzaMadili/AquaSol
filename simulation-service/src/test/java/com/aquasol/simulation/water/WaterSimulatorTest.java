package com.aquasol.simulation.water;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.aquasol.simulation.solar.SolarProperties;
import com.aquasol.simulation.solar.SolarSimulator;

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
    void tankIsNotRefilledWithoutFarmerAction() {
        // Depuis le sprint 4, la pompe ne demarre plus toute seule : seul l'agriculteur la lance.
        WaterSimulator sim = simulator(1000, 6);
        double max = 0;
        for (int i = 0; i < 100; i++) {
            max = Math.max(max, sim.tick().levelLiters());
        }
        assertTrue(max <= 1000, "le niveau n'aurait pas du remonter sans action, max=" + max);
        assertFalse(sim.isPumping());
    }

    @Test
    void pumpStartedByFarmerRefillsTankWithSolarEnergy() {
        // Panneaux a midi en mode accelere : chaque tick stocke environ 1 200 Wh.
        SolarSimulator solar = new SolarSimulator(
                new SolarProperties(15, "solar-1", 5_000, 1L, true),
                Clock.fixed(Instant.parse("2026-11-04T11:00:00Z"), ZoneOffset.UTC), new Random(7));
        for (int i = 0; i < 20; i++) {
            solar.tick();
        }
        WaterSimulator sim = simulator(1000, 6);
        sim.setSolarSimulator(solar);

        assertTrue(sim.startPump(), "la pompe doit demarrer : energie solaire stockee suffisante");
        double level = 1000;
        for (int i = 0; i < 30; i++) {
            level = sim.tick().levelLiters();
        }
        assertTrue(level > 2000, "la pompe aurait du remonter le niveau, niveau=" + level);
    }

    @Test
    void pumpRefusesToStartWithoutSolarEnergy() {
        WaterSimulator sim = simulator(1000, 8); // aucun simulateur solaire branche
        assertFalse(sim.startPump());
        assertEquals("Not enough stored solar energy to start the pump.", sim.pumpReadiness());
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
