package com.aquasol.notification.alert;

import java.time.Instant;

/** Ce que l API expose d une alerte (jamais l entite JPA, ni le champ metadata). */
public record AlertResponseDTO(
        Long id,
        Long farmId,
        String sourceService,
        AlertType alertType,
        AlertSeverity severity,
        String message,
        Instant createdAt,
        AlertStatus status) {

    public static AlertResponseDTO from(Alert a) {
        return new AlertResponseDTO(a.getId(), a.getFarmId(), a.getSourceService(), a.getAlertType(),
                a.getSeverity(), a.getMessage(), a.getCreatedAt(), a.getStatus());
    }
}
