
package com.aquasol.irrigation.entity;

import com.aquasol.irrigation.enums.IrrigationStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "irrigations")
public class Irrigation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long farmId;

    @Column(nullable = false)
    private Long parcelId;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IrrigationStatus status;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    private LocalDateTime stoppedAt;

    @Column(name = "planned_duration_minutes")
    private Integer plannedDurationMinutes;

    protected Irrigation() {
        // Required by JPA
    }

    public Irrigation(Long farmId, Long parcelId, Long userId) {
        this(farmId, parcelId, userId, null);
    }

    public Irrigation(Long farmId, Long parcelId, Long userId, Integer plannedDurationMinutes) {
        this.farmId = farmId;
        this.parcelId = parcelId;
        this.userId = userId;
        this.plannedDurationMinutes = plannedDurationMinutes;
        this.status = IrrigationStatus.RUNNING;
        this.startedAt = LocalDateTime.now();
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

    public IrrigationStatus getStatus() {
        return status;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getStoppedAt() {
        return stoppedAt;
    }

    public Integer getPlannedDurationMinutes() { return plannedDurationMinutes; }

    public void stop() {
        this.status = IrrigationStatus.STOPPED;
        this.stoppedAt = LocalDateTime.now();
    }

    public void complete() {
        this.status = IrrigationStatus.COMPLETED;
        this.stoppedAt = LocalDateTime.now();
    }
}
