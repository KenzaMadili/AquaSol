
package com.aquasol.irrigation.entity;

import com.aquasol.irrigation.enums.PumpStatus;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "pumps",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_pump_parcel",
                        columnNames = {"parcel_id"}
                )
        },
        indexes = {
                @Index(name = "idx_pump_farm", columnList = "farm_id"),
                @Index(name = "idx_pump_owner", columnList = "user_id")
        }
)
public class Pump {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "parcel_id", nullable = false)
    private Long parcelId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PumpStatus status = PumpStatus.UNKNOWN;

    @Column(name = "last_updated_at")
    private Instant lastUpdatedAt;

    @Column(name = "active_irrigation_id")
    private Long activeIrrigationId;

    @Column(name = "last_command_message", length = 500)
    private String lastCommandMessage;

    protected Pump() {
    }

    public Pump(Long farmId, Long parcelId, Long userId) {
        this.farmId = farmId;
        this.parcelId = parcelId;
        this.userId = userId;
        this.status = PumpStatus.UNKNOWN;
    }

    public Long getId() {
        return id;
    }

    public Long getFarmId() {
        return farmId;
    }

    public Long getParcelId() {
        return parcelId;
    }

    public Long getUserId() {
        return userId;
    }

    public PumpStatus getStatus() {
        return status;
    }

    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public Long getActiveIrrigationId() {
        return activeIrrigationId;
    }

    public String getLastCommandMessage() {
        return lastCommandMessage;
    }

    public void confirmRunning(Long irrigationId, Instant measuredAt) {
        this.status = PumpStatus.RUNNING;
        this.activeIrrigationId = irrigationId;
        this.lastUpdatedAt = measuredAt;
        this.lastCommandMessage = null;
    }

    public void confirmStopped(Instant measuredAt) {
        this.status = PumpStatus.STOPPED;
        this.activeIrrigationId = null;
        this.lastUpdatedAt = measuredAt;
        this.lastCommandMessage = null;
    }

    public void recordCommandFailure(String message) {
        this.lastCommandMessage = message;
    }
}