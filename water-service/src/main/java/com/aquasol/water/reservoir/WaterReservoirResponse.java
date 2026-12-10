package com.aquasol.water.reservoir;

import java.time.Instant;

public record WaterReservoirResponse(
        Long id,
        String tankId,
        Long farmId,
        double capacityLiters,
        double safetyReserveLiters,
        Instant updatedAt) {

    public static WaterReservoirResponse from(WaterReservoir reservoir) {
        return new WaterReservoirResponse(reservoir.getId(), reservoir.getTankId(), reservoir.getFarmId(),
                reservoir.getCapacityLiters(), reservoir.getSafetyReserveLiters(), reservoir.getUpdatedAt());
    }
}
