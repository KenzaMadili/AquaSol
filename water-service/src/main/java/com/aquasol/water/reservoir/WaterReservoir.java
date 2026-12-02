package com.aquasol.water.reservoir;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Configuration d'un réservoir gérée par Water Service. Farm Service reste propriétaire des fermes. */
@Entity
@Table(name = "water_reservoirs",
        uniqueConstraints = @UniqueConstraint(name = "uk_water_reservoir_tank", columnNames = "tank_id"))
public class WaterReservoir {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tank_id", nullable = false, unique = true, length = 100)
    private String tankId;

    /** Identifiant distant ; aucune FK entre bases de microservices. Null tant que non associé. */
    @Column(name = "farm_id")
    private Long farmId;

    @Column(name = "capacity_liters", nullable = false)
    private double capacityLiters;

    @Column(name = "safety_reserve_liters", nullable = false)
    private double safetyReserveLiters;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WaterReservoir() {}

    public WaterReservoir(String tankId, double capacityLiters, double safetyReserveLiters, Instant updatedAt) {
        this.tankId = tankId;
        this.capacityLiters = capacityLiters;
        this.safetyReserveLiters = safetyReserveLiters;
        this.updatedAt = updatedAt;
    }

    public Long getId() { return id; }
    public String getTankId() { return tankId; }
    public Long getFarmId() { return farmId; }
    public double getCapacityLiters() { return capacityLiters; }
    public double getSafetyReserveLiters() { return safetyReserveLiters; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void associateWith(Long farmId, Instant updatedAt) {
        this.farmId = farmId;
        this.updatedAt = updatedAt;
    }

    public void configure(double capacityLiters, double safetyReserveLiters, Instant updatedAt) {
        this.capacityLiters = capacityLiters;
        this.safetyReserveLiters = safetyReserveLiters;
        this.updatedAt = updatedAt;
    }
}
