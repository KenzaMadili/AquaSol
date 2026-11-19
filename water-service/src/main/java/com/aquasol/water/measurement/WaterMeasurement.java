package com.aquasol.water.measurement;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Une mesure d'eau recue du Simulation Service. Le Water Service est PROPRIETAIRE de ces donnees :
 * c'est lui qui les stocke et les expose (le Simulation Service ne les conserve pas).
 * Un couple (reservoir, instant) est unique : un message livre deux fois n'est enregistre qu'une fois.
 */
@Entity
@Table(name = "water_measurements",
        uniqueConstraints = @UniqueConstraint(name = "uk_water_tank_time", columnNames = {"tank_id", "recorded_at"}))
public class WaterMeasurement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tank_id", nullable = false, length = 100)
    private String tankId;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "capacity_liters", nullable = false)
    private double capacityLiters;

    @Column(name = "level_liters", nullable = false)
    private double levelLiters;

    @Column(name = "level_percent", nullable = false)
    private double levelPercent;

    @Column(name = "available_liters", nullable = false)
    private double availableLiters;

    @Column(name = "consumption_liters_per_hour", nullable = false)
    private double consumptionLitersPerHour;

    protected WaterMeasurement() {
        // requis par JPA
    }

    public WaterMeasurement(String tankId, Instant recordedAt, double capacityLiters, double levelLiters,
                            double levelPercent, double availableLiters, double consumptionLitersPerHour) {
        this.tankId = tankId;
        this.recordedAt = recordedAt;
        this.capacityLiters = capacityLiters;
        this.levelLiters = levelLiters;
        this.levelPercent = levelPercent;
        this.availableLiters = availableLiters;
        this.consumptionLitersPerHour = consumptionLitersPerHour;
    }

    public Long getId() { return id; }
    public String getTankId() { return tankId; }
    public Instant getRecordedAt() { return recordedAt; }
    public double getCapacityLiters() { return capacityLiters; }
    public double getLevelLiters() { return levelLiters; }
    public double getLevelPercent() { return levelPercent; }
    public double getAvailableLiters() { return availableLiters; }
    public double getConsumptionLitersPerHour() { return consumptionLitersPerHour; }
}
