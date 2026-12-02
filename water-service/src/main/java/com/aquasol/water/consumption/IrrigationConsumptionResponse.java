package com.aquasol.water.consumption;

import java.time.Instant;

public record IrrigationConsumptionResponse(Long irrigationId, String tankId, Instant startedAt, Instant stoppedAt,
                                             Double consumedLiters, String syncStatus) {
    public static IrrigationConsumptionResponse from(IrrigationWaterConsumption item) {
        return new IrrigationConsumptionResponse(item.getIrrigationId(), item.getTankId(), item.getStartedAt(),
                item.getStoppedAt(), item.getConsumedLiters(), item.getSyncStatus());
    }
}
