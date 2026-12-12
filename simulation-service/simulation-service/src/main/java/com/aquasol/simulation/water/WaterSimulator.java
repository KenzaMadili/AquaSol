package com.aquasol.simulation.water;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import com.aquasol.simulation.irrigation.ActiveIrrigations;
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
 *  - la pompe de remplissage est lancee par l'agriculteur, ou automatiquement sous pumpStartPercent
 *    (0 = mode manuel seul), et seulement s'il y a assez d'energie solaire stockee ;
 *  - la consommation de fond represente les autres usages que l'irrigation ;
 *  - les irrigations en cours (messages de l'irrigation-service) retirent en plus leur debit reel.
 *    Ce volume est calcule sur le temps reel ecoule, car une irrigation dure de vraies minutes,
 *    meme quand la simulation est acceleree pour une demo.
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
    private ActiveIrrigations irrigations;
    private Instant lastWallTick;

    @org.springframework.beans.factory.annotation.Value("${simulation.water.rain-collection-area-m2:100}")
    private double rainCollectionAreaM2;

    public WaterSimulator(WaterProperties props, Clock clock, Random random) {
        this.props = props;
        this.clock = clock;
        this.random = random;
        this.simulatedTime = clock.instant();
        this.lastWallTick = clock.instant();
        this.levelLiters = clamp(props.initialLevelLiters(), 0, props.capacityLiters());
        this.latest.set(buildReading(levelLiters, 0));
    }

    /** Fait avancer la simulation d'un pas et retourne la nouvelle mesure. */
    public synchronized WaterReading tick() {
        Instant now = clock.instant();
        simulatedTime = props.accelerated()
                ? simulatedTime.plus(Duration.ofMinutes(props.stepMinutes()))
                : now;
        double stepHours = props.stepMinutes() / 60.0;
        double realHours = Math.max(0, Duration.between(lastWallTick, now).toMillis() / 3_600_000d);
        lastWallTick = now;

        double consumption = consumptionAt(simulatedTime);
        double irrigationFlow = irrigations == null ? 0 : irrigations.totalFlowLitersPerHour();
        // Pluie recuperee : l'intensite simulee (mm/h) x duree du pas x surface de recuperation x 80 %.
        // 1 mm sur 1 m2 = 1 L. Avant, chaque observation ajoutait d'un coup toute la pluie (jusqu'a 1 400 L).
        double rainInflow = 0;
        if (weather != null) {
            WeatherEventDTO observation = weather.latest();
            if (observation != null) {
                rainInflow = Math.max(0, observation.precipitationMm()) * stepHours * rainCollectionAreaM2 * 0.8;
            }
        }
        double percent = levelLiters / props.capacityLiters() * 100.0;

        if (percent >= props.pumpStopPercent()) pumping = false;
        // Mode automatique : la pompe se lance sous le seuil, si l'energie solaire le permet.
        if (!pumping && props.pumpStartPercent() > 0 && percent <= props.pumpStartPercent() && hasEnergyForPump()) {
            pumping = true;
        }
        double inflow = 0;
        if (pumping && solar != null) {
            double pumpRate = props.pumpRateLitersPerHour();
            if (solar.consumeEnergy(pumpRate * stepHours * 1.5)) inflow = pumpRate;
            else pumping = false;
        }

        levelLiters = clamp(levelLiters + rainInflow + (inflow - consumption) * stepHours
                - irrigationFlow * realHours, 0, props.capacityLiters());

        // La consommation publiee inclut l'irrigation : le water-service en deduit l'eau reellement utilisee.
        WaterReading reading = buildReading(levelLiters, consumption + irrigationFlow);
        latest.set(reading);
        return reading;
    }

    @Autowired
    public void setSolarSimulator(SolarSimulator solar) { this.solar = solar; }

    @Autowired(required = false)
    public void setActiveIrrigations(ActiveIrrigations irrigations) { this.irrigations = irrigations; }

    /** Surface de recuperation de la pluie (m2) ; 0 desactive l'apport de pluie. */
    public void setRainCollectionAreaM2(double area) { this.rainCollectionAreaM2 = Math.max(0, area); }

    @Autowired
    public void setWeatherSimulationService(WeatherSimulationService weather) { this.weather = weather; }

    /** Derniere mesure generee (jamais null : une mesure initiale existe des le demarrage). */
    public WaterReading current() {
        return latest.get();
    }

    /** Demande explicite de remplissage depuis l'interface agriculteur. */
    public synchronized boolean startPump() {
        if (levelLiters >= props.capacityLiters() || !hasEnergyForPump()) return false;
        pumping = true;
        return true;
    }

    public synchronized void stopPump() { pumping = false; }
    public synchronized boolean isPumping() { return pumping; }
    public synchronized double solarStoredEnergyWh() { return solar == null ? 0 : solar.storedEnergyWh(); }

    public synchronized String pumpReadiness() {
        if (levelLiters >= props.capacityLiters()) return "Reservoir is already full.";
        if (!hasEnergyForPump()) return "Not enough stored solar energy to start the pump.";
        return null;
    }

    /** Energie necessaire pour un pas de pompage : 1,5 Wh par litre pompe. */
    private boolean hasEnergyForPump() {
        return solar != null
                && solar.storedEnergyWh() >= props.pumpRateLitersPerHour() * props.stepMinutes() / 60.0 * 1.5;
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
