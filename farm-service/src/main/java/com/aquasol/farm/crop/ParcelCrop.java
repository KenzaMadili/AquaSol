package com.aquasol.farm.crop;

import java.time.Instant;
import java.time.LocalDate;

import com.aquasol.farm.parcel.Parcel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** Association entre une culture et une parcelle (une parcelle garde l'historique de ses cultures). */
@Entity
@Table(name = "parcel_crops", indexes = @Index(name = "idx_parcel_crops_parcel", columnList = "parcel_id"))
public class ParcelCrop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parcel_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Parcel parcel;

    @Column(name = "crop_name", nullable = false, length = 100)
    private String cropName;

    @Column(name = "planting_date", nullable = false)
    private LocalDate plantingDate;

    @Column(name = "expected_harvest_date")
    private LocalDate expectedHarvestDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CropStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ParcelCrop() {
        // requis par JPA
    }

    public ParcelCrop(Parcel parcel, String cropName, LocalDate plantingDate, LocalDate expectedHarvestDate,
                      CropStatus status) {
        this.parcel = parcel;
        this.cropName = cropName;
        this.plantingDate = plantingDate;
        this.expectedHarvestDate = expectedHarvestDate;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(String cropName, LocalDate plantingDate, LocalDate expectedHarvestDate, CropStatus status) {
        this.cropName = cropName;
        this.plantingDate = plantingDate;
        this.expectedHarvestDate = expectedHarvestDate;
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Parcel getParcel() { return parcel; }
    public String getCropName() { return cropName; }
    public LocalDate getPlantingDate() { return plantingDate; }
    public LocalDate getExpectedHarvestDate() { return expectedHarvestDate; }
    public CropStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
