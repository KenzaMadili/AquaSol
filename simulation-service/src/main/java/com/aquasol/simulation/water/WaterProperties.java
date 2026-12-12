package com.aquasol.simulation.water;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Parametres de la simulation (voir application.yml, prefixe simulation.water). */
@ConfigurationProperties(prefix = "simulation.water")
public record WaterProperties(
        String tankId,
        double capacityLiters,
        double initialLevelLiters,
        double reservePercent,
        int stepMinutes,
        double baseConsumptionLitersPerHour,
        double pumpRateLitersPerHour,
        double pumpStartPercent,
        double pumpStopPercent,
        // false (defaut) : temps reel, la mesure porte l'heure reelle (regler tick 60000 ms / step 1 min).
        // true (demo) : chaque tick avance le temps simule de stepMinutes.
        boolean accelerated) {
}
