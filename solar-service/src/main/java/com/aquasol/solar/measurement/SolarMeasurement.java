package com.aquasol.solar.measurement;

import com.aquasol.solar.installation.SolarInstallation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "solar_measurements",
        indexes = @Index(name = "idx_solar_installation_time", columnList = "installation_id, measured_at"),
        uniqueConstraints = @UniqueConstraint(name = "uk_solar_dedupe", columnNames = {"installation_id", "measured_at", "measurement_type"}))
public class SolarMeasurement {
    @Id
    @Column(length = 160)
    private String measurementId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "installation_id", nullable = false)
    private SolarInstallation installation;

    @Column(name = "measurement_value", nullable = false)
    private double value;

    @Enumerated(EnumType.STRING)
    @Column(name = "measurement_type", nullable = false, length = 16)
    private MeasurementType measurementType;

    @Column(nullable = false, length = 8)
    private String unit;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt;

    @Column(length = 160)
    private String eventId;

    protected SolarMeasurement() { }

    public SolarMeasurement(String measurementId, SolarInstallation installation, double value,
                            MeasurementType measurementType, String unit, Instant measuredAt, String eventId) {
        this.measurementId = measurementId;
        this.installation = installation;
        this.value = value;
        this.measurementType = measurementType;
        this.unit = unit;
        this.measuredAt = measuredAt;
        this.eventId = eventId;
    }

    public String getMeasurementId() { return measurementId; }
    public SolarInstallation getInstallation() { return installation; }
    public double getValue() { return value; }
    public MeasurementType getMeasurementType() { return measurementType; }
    public String getUnit() { return unit; }
    public Instant getMeasuredAt() { return measuredAt; }
    public String getEventId() { return eventId; }
}
