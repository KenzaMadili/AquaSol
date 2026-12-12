
package com.aquasol.irrigation.entity;

import com.aquasol.irrigation.enums.IrrigationScheduleStatus;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "irrigation_schedules",
        indexes = {
                @Index(name = "idx_schedule_status_date",
                        columnList = "status, scheduled_at"),
                @Index(name = "idx_schedule_parcel",
                        columnList = "parcel_id")
        }
)
public class IrrigationSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "parcel_id", nullable = false)
    private Long parcelId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    /** Calculee a la programmation (surface et culture de la parcelle), reprise par l'arrosage. Null = defaut. */
    @Column(name = "soil_gain_percent_per_hour")
    private Double soilGainPercentPerHour;

    @Column(name = "irrigation_id", unique = true)
    private Long irrigationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IrrigationScheduleStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected IrrigationSchedule() {
    }

    public IrrigationSchedule(
            Long farmId,
            Long parcelId,
            Long userId,
            Instant scheduledAt,
            Integer durationMinutes) {

        this.farmId = farmId;
        this.parcelId = parcelId;
        this.userId = userId;
        this.scheduledAt = scheduledAt;
        this.durationMinutes = durationMinutes;
        this.status = IrrigationScheduleStatus.SCHEDULED;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getFarmId() { return farmId; }
    public Long getParcelId() { return parcelId; }
    public Long getUserId() { return userId; }
    public Long getIrrigationId() { return irrigationId; }
    public Instant getScheduledAt() { return scheduledAt; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public IrrigationScheduleStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }

    public void markAsRunning(Long irrigationId, Instant startedAt) {
        this.irrigationId = irrigationId;
        this.status = IrrigationScheduleStatus.RUNNING;
        this.startedAt = startedAt;
    }

    public void markAsCompleted(Instant completedAt) {
        this.status = IrrigationScheduleStatus.COMPLETED;
        this.completedAt = completedAt;
    }

    public void markAsFailed() {
        this.status = IrrigationScheduleStatus.FAILED;
    }

    public void cancel() {
        this.status = IrrigationScheduleStatus.CANCELLED;
    }

    public Double getSoilGainPercentPerHour() { return soilGainPercentPerHour; }

    public void setSoilGainPercentPerHour(Double soilGainPercentPerHour) { this.soilGainPercentPerHour = soilGainPercentPerHour; }
}