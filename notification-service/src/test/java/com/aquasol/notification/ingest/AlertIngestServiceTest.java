package com.aquasol.notification.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import com.aquasol.notification.alert.Alert;
import com.aquasol.notification.alert.AlertRepository;
import com.aquasol.notification.alert.AlertSeverity;
import com.aquasol.notification.alert.AlertStatus;
import com.aquasol.notification.alert.AlertType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AlertIngestServiceTest {

    private static final Instant OCCURRED = Instant.parse("2026-11-20T10:00:00Z");

    @Mock
    private AlertRepository repository;

    private AlertIngestService service;

    @BeforeEach
    void setUp() {
        service = new AlertIngestService(repository, JsonMapper.builder().build());
    }

    private static AlertEventDTO event(String eventId, Long farmId, String source, String type, String severity,
                                       String message, Instant occurredAt) {
        return new AlertEventDTO(eventId, farmId, source, type, severity, message, occurredAt, Map.of("levelPercent", "8"));
    }

    private static AlertEventDTO valid() {
        return event("evt-1", 5L, "water-service", "WATER_LEVEL_CRITICAL", "CRITICAL",
                "Niveau d eau critique : 8 %", OCCURRED);
    }

    private void assertInvalid(AlertEventDTO event, String expectedMessagePart) {
        assertThatThrownBy(() -> service.ingest(event))
                .isInstanceOf(InvalidAlertEventException.class)
                .hasMessageContaining(expectedMessagePart);
        verifyNoInteractions(repository);
    }

    @Test
    void createsAnAlertFromAValidEvent() {
        boolean created = service.ingest(valid());

        assertThat(created).isTrue();
        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(repository).saveAndFlush(captor.capture());
        Alert alert = captor.getValue();
        assertThat(alert.getEventId()).isEqualTo("evt-1");
        assertThat(alert.getFarmId()).isEqualTo(5L);
        assertThat(alert.getSourceService()).isEqualTo("water-service");
        assertThat(alert.getAlertType()).isEqualTo(AlertType.WATER_LEVEL_CRITICAL);
        assertThat(alert.getSeverity()).isEqualTo(AlertSeverity.CRITICAL);
        assertThat(alert.getMessage()).isEqualTo("Niveau d eau critique : 8 %");
        assertThat(alert.getOccurredAt()).isEqualTo(OCCURRED);
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.NEW);
        assertThat(alert.getCreatedAt()).isNotNull();
        assertThat(alert.getMetadata()).contains("levelPercent");
    }

    @Test
    void acceptsAnEventWithoutMetadata() {
        AlertEventDTO e = new AlertEventDTO("evt-2", 5L, "weather-service", "WEATHER_EVENT", "INFO",
                "Orage prevu", OCCURRED, null);

        assertThat(service.ingest(e)).isTrue();

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getMetadata()).isNull();
    }

    @Test
    void ignoresAnEventAlreadyProcessed() {
        when(repository.existsByEventId("evt-1")).thenReturn(true);

        assertThat(service.ingest(valid())).isFalse();

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void treatsAUniqueConstraintViolationAsADuplicate() {
        // deux copies de l evenement traitees en meme temps : la seconde est refusee par la base
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_alert_event_id"));

        assertThat(service.ingest(valid())).isFalse();
    }

    @Test
    void rejectsAnEmptyEvent() {
        assertInvalid(null, "vide");
    }

    @Test
    void rejectsAMissingEventId() {
        assertInvalid(event(" ", 5L, "water-service", "PUMP_ANOMALY", "WARNING", "m", OCCURRED), "eventId");
    }

    @Test
    void rejectsAMissingOrInvalidFarmId() {
        assertInvalid(event("e", null, "water-service", "PUMP_ANOMALY", "WARNING", "m", OCCURRED), "farmId");
        assertInvalid(event("e", 0L, "water-service", "PUMP_ANOMALY", "WARNING", "m", OCCURRED), "farmId");
    }

    @Test
    void rejectsAMissingSourceService() {
        assertInvalid(event("e", 5L, null, "PUMP_ANOMALY", "WARNING", "m", OCCURRED), "sourceService");
    }

    @Test
    void rejectsAnUnknownAlertType() {
        assertInvalid(event("e", 5L, "water-service", "TSUNAMI", "WARNING", "m", OCCURRED), "alertType inconnu");
    }

    @Test
    void rejectsAMissingAlertType() {
        assertInvalid(event("e", 5L, "water-service", null, "WARNING", "m", OCCURRED), "alertType");
    }

    @Test
    void rejectsAnUnknownSeverity() {
        assertInvalid(event("e", 5L, "water-service", "PUMP_ANOMALY", "GRAVE", "m", OCCURRED), "severity inconnue");
    }

    @Test
    void rejectsAMissingMessageOrDate() {
        assertInvalid(event("e", 5L, "water-service", "PUMP_ANOMALY", "WARNING", "  ", OCCURRED), "message");
        assertInvalid(event("e", 5L, "water-service", "PUMP_ANOMALY", "WARNING", "m", null), "occurredAt");
    }

    @Test
    void rejectsATooLongMessage() {
        assertInvalid(event("e", 5L, "water-service", "PUMP_ANOMALY", "WARNING", "x".repeat(501), OCCURRED), "trop long");
    }

    @Test
    void rejectsTooMuchMetadata() {
        Map<String, String> big = new HashMap<>();
        for (int i = 0; i < 21; i++) {
            big.put("k" + i, "v");
        }
        AlertEventDTO e = new AlertEventDTO("e", 5L, "water-service", "PUMP_ANOMALY", "WARNING", "m", OCCURRED, big);
        assertInvalid(e, "metadata");
    }
}
