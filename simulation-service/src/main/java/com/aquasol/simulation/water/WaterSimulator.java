package com.aquasol.simulation.water;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

/**
 * Genere l'evolution du niveau d'eau d'un reservoir.
 *
 * A chaque tick (qui represente stepMinutes minutes simulees) :
 *   nouveau niveau = ancien niveau + apport de la pompe - consommation, borne dans [0, capacite]
 *
 *  - la consommation suit un profil journalier (pics matin et soir) + du bruit aleatoire ;
 *  - la pompe de remplissage demarre sous pumpStartPercent et s'arrete au-dessus de pumpStopPercent.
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
        double percent = levelLiters / props.capacityLiters() * 100.0;

        if (pumping && percent >= props.pumpStopPercent()) {
            pumping = false;
        } else if (!pumping && percent <= props.pumpStartPercent()) {
            pumping = true;
        }
        double inflow = pumping ? props.pumpRateLitersPerHour() * (1 + (random.nextDouble() - 0.5) * 0.1) : 0;

        levelLiters = clamp(levelLiters + (inflow - consumption) * stepHours, 0, props.capacityLiters());

        WaterReading reading = buildReading(levelLiters, consumption);
        latest.set(reading);
        return reading;
    }

    /** Derniere mesure generee (jamais null : une mesure initiale existe des le demarrage). */
    public WaterReading current() {
        return latest.get();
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
