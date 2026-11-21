package com.aquasol.notification.alert;

import java.time.Instant;
import java.util.Map;

/**
 * Detail d une alerte (AQUA-41). Jamais l entite JPA : ni eventId, ni le champ brut metadata.
 * contextSummary ne contient que des informations non sensibles ; map vide si aucun contexte.
 */
public record AlertDetailsResponseDTO(
        Long id,
        Long farmId,
        String sourceService,
        AlertType alertType,
        AlertSeverity severity,
        String message,
        Instant createdAt,
        Instant occurredAt,
        AlertStatus status,
        Map<String, String> contextSummary) {

    public static AlertDetailsResponseDTO from(Alert a, Map<String, String> contextSummary) {
        return new AlertDetailsResponseDTO(a.getId(), a.getFarmId(), a.getSourceService(), a.getAlertType(),
                a.getSeverity(), a.getMessage(), a.getCreatedAt(), a.getOccurredAt(), a.getStatus(),
                contextSummary == null ? Map.of() : contextSummary);
    }
}
