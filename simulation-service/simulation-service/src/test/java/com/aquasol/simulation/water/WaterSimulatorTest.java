package com.aquasol.simulation.water;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.aquasol.simulation.irrigation.ActiveIrrigations;
import com.aquasol.simulation.irrigation.IrrigationCommand;
import com.aquasol.simulation.solar.SolarProperties;
import com.aquasol.simulation.solar.SolarSimulator;
import com.aquasol.simulation.weather.dto.WeatherEventDTO;
import com.aquasol.simulation.weather.model.WeatherScenario;
import com.aquasol.simulation.weather.service.WeatherSimulationService;

class WaterSimulatorTest {

    private static final Instant NOW = Instant.parse("2026-11-04T10:15:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static WaterProperties props(double initialLevel) {
        return props(initialLevel, 30);
    }

    private static WaterProperties props(double initialLevel, double pumpStartPercent) {
        return new WaterProperties("tank-1", 10_000, initialLevel, 10, 15, 120, 600, pumpStartPercent, 80, true);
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
    void tankIsNotRefilledWithoutSolarEnergy() {
        // Sans energie solaire, ni le mode automatique ni personne ne peut lancer la pompe.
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
        SolarSimulator solar = chargedSolar();
        WaterSimulator sim = new WaterSimulator(props(1000, 0), CLOCK, new Random(6)); // 0 = mode manuel seul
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
    void pumpStartsAutomaticallyBelowThresholdWhenSolarEnergyIsStored() {
        WaterSimulator sim = simulator(1000, 9); // 10 %, sous le seuil automatique de 30 %
        sim.setSolarSimulator(chargedSolar());

        sim.tick();

        assertTrue(sim.isPumping(), "la pompe aurait du demarrer automatiquement");
    }

    @Test
    void manualModeNeverStartsThePumpAlone() {
        WaterSimulator sim = new WaterSimulator(props(1000, 0), CLOCK, new Random(10));
        sim.setSolarSimulator(chargedSolar());

        sim.tick();

        assertFalse(sim.isPumping());
    }

    @Test
    void runningIrrigationDrawsItsRealFlowFromTheTank() {
        MovingClock clock = new MovingClock(NOW);
        WaterSimulator sim = new WaterSimulator(props(6500, 0), clock, new Random(11));
        ActiveIrrigations irrigations = new ActiveIrrigations();
        sim.setActiveIrrigations(irrigations);

        clock.advance(Duration.ofMinutes(10));
        double withoutIrrigation = 6500 - sim.tick().levelLiters();

        irrigations.start(new IrrigationCommand(1L, 1L, 2L, 10.0)); // 10 L/min
        clock.advance(Duration.ofMinutes(10));
        WaterReading during = sim.tick();
        double drop = (6500 - withoutIrrigation) - during.levelLiters();

        // 10 minutes reelles a 10 L/min = 100 L en plus de la consommation de fond (environ 40 L par pas)
        assertTrue(drop > 100 && drop < 200, "baisse inattendue pendant l'irrigation : " + drop);
        assertTrue(during.consumptionLitersPerHour() >= 600, "la consommation publiee doit inclure l'irrigation");

        irrigations.stop(1L);
        clock.advance(Duration.ofMinutes(10));
        assertTrue(sim.tick().consumptionLitersPerHour() < 600, "apres l'arret, plus de debit d'irrigation");
    }

    @Test
    void rainAddsWaterProportionallyToTimeNotAllAtOnce() {
        WaterSimulator sim = new WaterSimulator(props(5000, 0), CLOCK, new Random(12));
        sim.setRainCollectionAreaM2(100);
        WeatherEventDTO heavyRain = new WeatherEventDTO(WeatherScenario.RAINY, 18, 90, 18.0, 10, NOW);
        sim.setWeatherSimulationService(new WeatherSimulationService(null, null) {
            @Override public WeatherEventDTO latest() { return heavyRain; }
        });

        double level = sim.tick().levelLiters();

        // 18 mm/h x 0,25 h x 100 m2 x 80 % = 360 L, moins la consommation de fond (environ 30 L)
        assertTrue(level > 5300 && level < 5370, "apport de pluie inattendu : " + (level - 5000));
    }

    private static SolarSimulator chargedSolar() {
        // Panneaux a midi en mode accelere : chaque tick stocke environ 1 200 Wh.
        SolarSimulator solar = new SolarSimulator(
                new SolarProperties(15, "solar-1", 5_000, 1L, true),
                Clock.fixed(Instant.parse("2026-11-04T11:00:00Z"), ZoneOffset.UTC), new Random(7));
        for (int i = 0; i < 20; i++) {
            solar.tick();
        }
        return solar;
    }

    /** Horloge de test qui n'avance que sur demande. */
    private static final class MovingClock extends Clock {
        private Instant now;
        MovingClock(Instant start) { this.now = start; }
        void advance(Duration duration) { now = now.plus(duration); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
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
