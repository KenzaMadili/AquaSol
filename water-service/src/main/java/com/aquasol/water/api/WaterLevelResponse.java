package com.aquasol.water.api;

import java.time.Instant;

import com.aquasol.water.measurement.WaterMeasurement;

/** AQUA-19 : niveau actuel du reservoir. */
public record WaterLevelResponse(
        String tankId,
        Instant timestamp,
        double capacityLiters,
        double levelLiters,
        double levelPercent) {

    public static WaterLevelResponse from(WaterMeasurement m) {
        return new WaterLevelResponse(m.getTankId(), m.getRecordedAt(), m.getCapacityLiters(),
                m.getLevelLiters(), m.getLevelPercent());
    }
}
