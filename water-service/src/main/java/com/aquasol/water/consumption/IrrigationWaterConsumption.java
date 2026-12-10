package com.aquasol.water.consumption;

import java.time.Instant;
import jakarta.persistence.*;

@Entity
@Table(name = "irrigation_water_consumptions", uniqueConstraints =
        @UniqueConstraint(name = "uk_water_irrigation_id", columnNames = "irrigation_id"))
public class IrrigationWaterConsumption {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "irrigation_id", nullable = false) private Long irrigationId;
    @Column(name = "farm_id", nullable = false) private Long farmId;
    @Column(name = "tank_id", nullable = false) private String tankId;
    @Column(name = "started_at", nullable = false) private Instant startedAt;
    @Column(name = "stopped_at", nullable = false) private Instant stoppedAt;
    @Column(name = "consumed_liters") private Double consumedLiters;
    @Column(name = "sync_status", nullable = false) private String syncStatus;
    @Column(name = "recorded_at", nullable = false) private Instant recordedAt;
    protected IrrigationWaterConsumption() { }
    public IrrigationWaterConsumption(IrrigationConsumptionEvent event, String tankId, Double liters, String status, Instant now) {
        irrigationId = event.irrigationId(); farmId = event.farmId(); this.tankId = tankId;
        startedAt = event.startedAt(); stoppedAt = event.stoppedAt(); consumedLiters = liters; syncStatus = status; recordedAt = now;
    }
    public Long getIrrigationId() { return irrigationId; }
    public Long getFarmId() { return farmId; }
    public Double getConsumedLiters() { return consumedLiters; }
    public String getSyncStatus() { return syncStatus; }
    public Instant getStartedAt() { return startedAt; }
    public String getTankId() { return tankId; }
    public Instant getStoppedAt() { return stoppedAt; }
}
