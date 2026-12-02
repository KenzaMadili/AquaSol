package com.aquasol.simulation.water;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import com.aquasol.simulation.solar.SolarSimulator;
import com.aquasol.simulation.weather.service.WeatherSimulationService;
import com.aquasol.simulation.weather.dto.WeatherEventDTO;

/**
 * Genere l'evolution du niveau d'eau d'un reservoir.
 *
 * A chaque tick (qui represente stepMinutes minutes simulees) :
 *   nouveau niveau = ancien niveau + apport de la pompe - consommation, borne dans [0, capacite]
 *
 *  - la consommation suit un profil journalier (pics matin et soir) + du bruit aleatoire ;
 *  - le remplissage de la pompe est déclenché uniquement par l'agriculteur ;
 *  - la consommation simulée représente les autres usages que l'irrigation.
 */
@Component
public class WaterSimulator {

    private final WaterProperties props;
    private final Clock clock;
    private final Random random;
    private final AtomicReference<WaterReading> latest = new AtomicReference<>();

    private Instant simulatedTime;
    private double levelLiters;
    private boolean pumping = false;
    private SolarSimulator solar;
    private WeatherSimulationService weather;
    private Instant lastRainAt;

    @org.springframework.beans.factory.annotation.Value("${simulation.water.rain-collection-area-m2:100}")
    private double rainCollectionAreaM2;

    public WaterSimulator(WaterProperties props, Clock clock, Random random) {
        this.props = props;
        this.clock = clock;
        this.random = random;
        this.simulatedTime = clock.instant();
        this.levelLiters = clamp(props.initialLevelLiters(), 0, props.capacityLiters());
        this.latest.set(buildReading(levelLiters, 0));
    }

    /** Fait avancer la simulation d'un pas et retourne la nouvelle mesure. */
    public synchronized WaterReading tick() {
        simulatedTime = simulatedTime.plus(Duration.ofMinutes(props.stepMinutes()));
        double stepHours = props.stepMinutes() / 60.0;

        double consumption = consumptionAt(simulatedTime);
        double rainInflow = 0;
        if (weather != null) {
            WeatherEventDTO observation = weather.latest();
            if (observation != null && observation.generatedAt() != null
                    && (lastRainAt == null || observation.generatedAt().isAfter(lastRainAt))) {
                rainInflow = Math.max(0, observation.precipitationMm()) * rainCollectionAreaM2 * 0.8;
                lastRainAt = observation.generatedAt();
            }
        }
        double percent = levelLiters / props.capacityLiters() * 100.0;

        if (percent >= props.pumpStopPercent()) pumping = false;
        double inflow = 0;
        if (pumping && solar != null) {
            double pumpRate = props.pumpRateLitersPerHour();
            if (solar.consumeEnergy(pumpRate * stepHours * 1.5)) inflow = pumpRate;
            else pumping = false;
        }

        levelLiters = clamp(levelLiters + rainInflow + (inflow - consumption) * stepHours, 0, props.capacityLiters());

        WaterReading reading = buildReading(levelLiters, consumption);
        latest.set(reading);
        return reading;
    }

    @Autowired
    public void setSolarSimulator(SolarSimulator solar) { this.solar = solar; }

    @Autowired
    public void setWeatherSimulationService(WeatherSimulationService weather) { this.weather = weather; }

    /** Derniere mesure generee (jamais null : une mesure initiale existe des le demarrage). */
    public WaterReading current() {
        return latest.get();
    }

    /** Demande explicite de remplissage depuis l'interface agriculteur. */
    public synchronized boolean startPump() {
        if (levelLiters >= props.capacityLiters() || solar == null
                || solar.storedEnergyWh() < props.pumpRateLitersPerHour() * props.stepMinutes() / 60.0 * 1.5) return false;
        pumping = true;
        return true;
    }

    public synchronized void stopPump() { pumping = false; }
    public synchronized boolean isPumping() { return pumping; }
    public synchronized double solarStoredEnergyWh() { return solar == null ? 0 : solar.storedEnergyWh(); }

    public synchronized String pumpReadiness() {
        if (levelLiters >= props.capacityLiters()) return "Reservoir is already full.";
        if (solar == null || solar.storedEnergyWh() < props.pumpRateLitersPerHour() * props.stepMinutes() / 60.0 * 1.5)
            return "Not enough stored solar energy to start the pump.";
        return null;
    }

    private double consumptionAt(Instant time) {
        int hour = time.atZone(ZoneOffset.UTC).getHour();
        double profile;
        if (hour >= 6 && hour <= 8) {
            profile = 2.0;        // pic du matin
        } else if (hour >= 12 && hour <= 13) {
            profile = 1.3;        // midi
        } else if (hour >= 17 && hour <= 19) {
            profile = 1.7;        // pic du soir
        } else if (hour >= 22 || hour <= 4) {
            profile = 0.3;        // nuit
        } else {
            profile = 1.0;
        }
        double noise = 1 + (random.nextDouble() - 0.5) * 0.3; // +/- 15 %
        return Math.max(0, props.baseConsumptionLitersPerHour() * profile * noise);
    }

    private WaterReading buildReading(double level, double consumption) {
        double capacity = props.capacityLiters();
        double reserve = capacity * props.reservePercent() / 100.0;
        return new WaterReading(
                props.tankId(),
                clock.instant(),
                capacity,
                round1(level),
                round1(level / capacity * 100.0),
                round1(Math.max(0, level - reserve)),
                round1(consumption));
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
