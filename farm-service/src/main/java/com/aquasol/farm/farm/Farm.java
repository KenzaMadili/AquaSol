package com.aquasol.farm.farm;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Exploitation agricole.
 * ownerId = identifiant (claim "sub" du JWT) de l'utilisateur du User Service.
 * Aucune cle etrangere : chaque microservice a sa propre base.
 */
@Entity
@Table(name = "farms", indexes = @Index(name = "idx_farms_owner", columnList = "owner_id"))
public class Farm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 255)
    private String location;

    @Column(name = "area_hectares", nullable = false, precision = 12, scale = 2)
    private BigDecimal areaHectares;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Farm() {
        // requis par JPA
    }

    public Farm(String name, String location, BigDecimal areaHectares, Long ownerId) {
        this.name = name;
        this.location = location;
        this.areaHectares = areaHectares;
        this.ownerId = ownerId;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(String name, String location, BigDecimal areaHectares) {
        this.name = name;
        this.location = location;
        this.areaHectares = areaHectares;
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getLocation() { return location; }
    public BigDecimal getAreaHectares() { return areaHectares; }
    public Long getOwnerId() { return ownerId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
