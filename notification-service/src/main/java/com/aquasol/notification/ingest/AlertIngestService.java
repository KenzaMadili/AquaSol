package com.aquasol.notification.ingest;

import java.util.Map;

import com.aquasol.notification.alert.Alert;
import com.aquasol.notification.alert.AlertRepository;
import com.aquasol.notification.alert.AlertSeverity;
import com.aquasol.notification.alert.AlertType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Valide un evenement d alerte et l enregistre, sans doublon (idempotence sur eventId). */
@Service
public class AlertIngestService {

    private static final Logger log = LoggerFactory.getLogger(AlertIngestService.class);

    static final int MAX_METADATA_ENTRIES = 20;
    static final int MAX_METADATA_JSON_LENGTH = 2000;
    static final int MAX_MESSAGE_LENGTH = 500;
    static final int MAX_ID_LENGTH = 100;

    private final AlertRepository repository;
    private final JsonMapper jsonMapper;

    public AlertIngestService(AlertRepository repository, JsonMapper jsonMapper) {
        this.repository = repository;
        this.jsonMapper = jsonMapper;
    }

    /**
     * Pas de @Transactional ici : si deux copies du meme evenement arrivent en meme temps, la contrainte
     * d unicite refuse la seconde et on la traite comme un doublon, sans transaction a moitie annulee.
     *
     * @return true si l alerte a ete creee, false si l evenement avait deja ete traite
     * @throws InvalidAlertEventException si l evenement est invalide
     */
    public boolean ingest(AlertEventDTO e) {
        Alert alert = toAlert(e);

        if (repository.existsByEventId(alert.getEventId())) {
            log.info("Evenement deja traite, ignore : {}", alert.getEventId());
            return false;
        }
        try {
            repository.saveAndFlush(alert);
        } catch (DataIntegrityViolationException duplicate) {
            log.info("Evenement deja traite (concurrence), ignore : {}", alert.getEventId());
            return false;
        }
        log.info("Alerte creee : {} {} (exploitation {}, source {})",
                alert.getSeverity(), alert.getAlertType(), alert.getFarmId(), alert.getSourceService());
        return true;
    }

    private Alert toAlert(AlertEventDTO e) {
        if (e == null) {
            throw new InvalidAlertEventException("Evenement vide");
        }
        String eventId = requireText(e.eventId(), "eventId", MAX_ID_LENGTH);
        if (e.farmId() == null || e.farmId() <= 0) {
            throw new InvalidAlertEventException("farmId obligatoire (entier > 0)");
        }
        String source = requireText(e.sourceService(), "sourceService", MAX_ID_LENGTH);
        AlertType type = parseType(e.alertType());
        AlertSeverity severity = parseSeverity(e.severity());
        String message = requireText(e.message(), "message", MAX_MESSAGE_LENGTH);
        if (e.occurredAt() == null) {
            throw new InvalidAlertEventException("occurredAt obligatoire");
        }
        return new Alert(eventId, e.farmId(), source, type, severity, message, e.occurredAt(),
                serializeMetadata(e.metadata()));
    }

    private static String requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new InvalidAlertEventException(field + " obligatoire");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new InvalidAlertEventException(field + " trop long (max " + maxLength + " caracteres)");
        }
        return trimmed;
    }

    private static AlertType parseType(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidAlertEventException("alertType obligatoire");
        }
        try {
            return AlertType.valueOf(value.trim());
        } catch (IllegalArgumentException ex) {
            throw new InvalidAlertEventException("alertType inconnu : " + value);
        }
    }

    private static AlertSeverity parseSeverity(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidAlertEventException("severity obligatoire");
        }
        try {
            return AlertSeverity.valueOf(value.trim());
        } catch (IllegalArgumentException ex) {
            throw new InvalidAlertEventException("severity inconnue : " + value);
        }
    }

    private String serializeMetadata(Map<String, String> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }
        if (metadata.size() > MAX_METADATA_ENTRIES) {
            throw new InvalidAlertEventException("metadata : " + MAX_METADATA_ENTRIES + " entrees maximum");
        }
        String json;
        try {
            json = jsonMapper.writeValueAsString(metadata);
        } catch (JacksonException ex) {
            throw new InvalidAlertEventException("metadata illisible");
        }
        if (json.length() > MAX_METADATA_JSON_LENGTH) {
            throw new InvalidAlertEventException("metadata trop volumineux (max " + MAX_METADATA_JSON_LENGTH + ")");
        }
        return json;
    }
}
