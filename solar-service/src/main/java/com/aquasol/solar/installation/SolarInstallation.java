package com.aquasol.solar.installation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "solar_installations")
public class SolarInstallation {
    @Id
    @Column(length = 120)
    private String installationId;

    @Column(nullable = false, updatable = false)
    private Instant firstSeenAt;

    @Column(name = "farm_id", nullable = false, updatable = false)
    private Long farmId;

    protected SolarInstallation() { }

    public SolarInstallation(String installationId, Instant firstSeenAt, Long farmId) {
        this.installationId = installationId;
        this.firstSeenAt = firstSeenAt;
        this.farmId = farmId;
    }

    public String getInstallationId() { return installationId; }
    public Instant getFirstSeenAt() { return firstSeenAt; }
    public Long getFarmId() { return farmId; }
}
