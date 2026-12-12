package com.aquasol.farm.parcel;

import java.math.BigDecimal;
import java.time.Instant;

import com.aquasol.farm.farm.Farm;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Parcelle d'une exploitation. La relation Farm -> Parcel est dans la MEME base (meme service),
 * donc une vraie cle etrangere est possible. Supprimer l'exploitation supprime ses parcelles.
 */
@Entity
@Table(name = "parcels", indexes = @Index(name = "idx_parcels_farm", columnList = "farm_id"))
public class Parcel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 255)
    private String location;

    @Column(name = "area_hectares", nullable = false, precision = 12, scale = 2)
    private BigDecimal areaHectares;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "farm_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Farm farm;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Parcel() {
        // requis par JPA
    }

    public Parcel(String name, String location, BigDecimal areaHectares, Farm farm) {
        this.name = name;
        this.location = location;
        this.areaHectares = areaHectares;
        this.farm = farm;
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
    public Farm getFarm() { return farm; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
