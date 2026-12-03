package com.aquasol.water.api;

import java.time.Instant;

import com.aquasol.water.measurement.WaterMeasurement;

/**
 * AQUA-19 : niveau actuel du reservoir.
 * Le seuil critique est defini a un seul endroit (water.critical-level-percent) et renvoye avec le niveau,
 * pour que le frontend et le Notification Service utilisent la meme valeur.
 */
public record WaterLevelResponse(
        String tankId,
        Instant timestamp,
        double capacityLiters,
        double levelLiters,
        double levelPercent,
        double criticalLevelPercent,
        boolean belowCriticalLevel,
        double safetyReserveLiters,
        double availableLiters) {

    public static WaterLevelResponse from(WaterMeasurement m, double criticalLevelPercent,
                                          double safetyReserveLiters) {
        return from(m, criticalLevelPercent, safetyReserveLiters, m.getCapacityLiters());
    }

    public static WaterLevelResponse from(WaterMeasurement m, double criticalLevelPercent,
                                          double safetyReserveLiters, double configuredCapacityLiters) {
        double percent = configuredCapacityLiters > 0 ? m.getLevelLiters() * 100 / configuredCapacityLiters : m.getLevelPercent();
        return new WaterLevelResponse(m.getTankId(), m.getRecordedAt(), configuredCapacityLiters,
                m.getLevelLiters(), percent, criticalLevelPercent,
                percent < criticalLevelPercent, safetyReserveLiters,
                Math.max(0, m.getLevelLiters() - safetyReserveLiters));
    }
}
