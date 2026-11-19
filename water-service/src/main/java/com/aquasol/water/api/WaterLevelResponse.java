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
        boolean belowCriticalLevel) {

    public static WaterLevelResponse from(WaterMeasurement m, double criticalLevelPercent) {
        return new WaterLevelResponse(m.getTankId(), m.getRecordedAt(), m.getCapacityLiters(),
                m.getLevelLiters(), m.getLevelPercent(), criticalLevelPercent,
                m.getLevelPercent() < criticalLevelPercent);
    }
}
