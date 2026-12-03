package com.aquasol.water.api;

import java.time.Instant;

import com.aquasol.water.measurement.WaterMeasurement;

public record WaterPoint(
        Instant timestamp,
        double levelLiters,
        double levelPercent,
        double availableLiters,
        double consumptionLitersPerHour) {

    public static WaterPoint from(WaterMeasurement m) {
        return new WaterPoint(m.getRecordedAt(), m.getLevelLiters(), m.getLevelPercent(),
                m.getAvailableLiters(), m.getConsumptionLitersPerHour());
    }

    public static WaterPoint from(WaterMeasurement m, double capacityLiters, double safetyReserveLiters) {
        double percent = capacityLiters > 0 ? m.getLevelLiters() * 100 / capacityLiters : m.getLevelPercent();
        return new WaterPoint(m.getRecordedAt(), m.getLevelLiters(), percent,
                Math.max(0, m.getLevelLiters() - safetyReserveLiters), m.getConsumptionLitersPerHour());
    }
}
