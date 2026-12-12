package com.aquasol.notification.ingest;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * CONTRAT D EVENEMENT COMMUN : ce que chaque service producteur publie sur alerts.exchange
 * (cle alert.<service>.<type>). Documente dans le README. Les champs inconnus sont ignores
 * pour rester compatible si le contrat s enrichit.
 * alertType et severity restent des chaines : un type inconnu est refuse avec un message clair.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertEventDTO(
        String eventId,
        Long farmId,
        String sourceService,
        String alertType,
        String severity,
        String message,
        Instant occurredAt,
        Map<String, String> metadata) {
}
