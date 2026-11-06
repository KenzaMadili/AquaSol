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
        double pumpStopPercent) {
}
