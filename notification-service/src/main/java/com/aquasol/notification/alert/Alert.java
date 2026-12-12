package com.aquasol.notification.alert;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Une alerte enregistree. Le Notification Service en est PROPRIETAIRE.
 * eventId est unique : un evenement livre deux fois ne cree qu une alerte (idempotence).
 */
@Entity
@Table(name = "alerts",
        uniqueConstraints = @UniqueConstraint(name = "uk_alert_event_id", columnNames = "event_id"),
        indexes = @Index(name = "idx_alert_farm_created", columnList = "farm_id, created_at"))
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 100)
    private String eventId;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "source_service", nullable = false, length = 100)
    private String sourceService;

    @Enumerated(EnumType.STRING)
    @Column(name = "alert_type", nullable = false, length = 50)
    private AlertType alertType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertSeverity severity;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertStatus status;

    /** Contexte (JSON texte, non sensible), expose plus tard par AQUA-41. */
    @Column(length = 2000)
    private String metadata;

    protected Alert() {
        // requis par JPA
    }

    public Alert(String eventId, Long farmId, String sourceService, AlertType alertType, AlertSeverity severity,
                 String message, Instant occurredAt, String metadata) {
        this.eventId = eventId;
        this.farmId = farmId;
        this.sourceService = sourceService;
        this.alertType = alertType;
        this.severity = severity;
        this.message = message;
        this.occurredAt = occurredAt;
        this.metadata = metadata;
        this.createdAt = Instant.now();
        this.status = AlertStatus.NEW;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public Long getFarmId() { return farmId; }
    public String getSourceService() { return sourceService; }
    public AlertType getAlertType() { return alertType; }
    public AlertSeverity getSeverity() { return severity; }
    public String getMessage() { return message; }
    public Instant getOccurredAt() { return occurredAt; }
    public Instant getCreatedAt() { return createdAt; }
    public AlertStatus getStatus() { return status; }
    public String getMetadata() { return metadata; }

    public void setStatus(AlertStatus status) { this.status = status; }
}
