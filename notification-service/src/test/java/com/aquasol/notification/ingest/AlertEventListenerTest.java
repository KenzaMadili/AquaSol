package com.aquasol.notification.ingest;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AlertEventListenerTest {

    @Mock
    private AlertIngestService ingestService;

    private AlertEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new AlertEventListener(JsonMapper.builder().build(), ingestService);
    }

    private static Message json(String body) {
        return new Message(body.getBytes(UTF_8));
    }

    @Test
    void parsesTheEventAndIgnoresUnknownFields() {
        listener.onMessage(json("""
                {"eventId":"evt-1","farmId":5,"sourceService":"water-service","alertType":"WATER_LEVEL_CRITICAL",
                 "severity":"CRITICAL","message":"Niveau critique","occurredAt":"2026-11-20T10:00:00Z",
                 "metadata":{"levelPercent":"8"},"champInconnu":"x"}"""));

        ArgumentCaptor<AlertEventDTO> captor = ArgumentCaptor.forClass(AlertEventDTO.class);
        verify(ingestService).ingest(captor.capture());
        AlertEventDTO e = captor.getValue();
        assertThat(e.eventId()).isEqualTo("evt-1");
        assertThat(e.farmId()).isEqualTo(5L);
        assertThat(e.alertType()).isEqualTo("WATER_LEVEL_CRITICAL");
        assertThat(e.occurredAt()).isEqualTo(Instant.parse("2026-11-20T10:00:00Z"));
        assertThat(e.metadata()).containsEntry("levelPercent", "8");
    }

    @Test
    void rejectsUnreadableJsonWithoutRequeue() {
        assertThatThrownBy(() -> listener.onMessage(json("pas du json")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verify(ingestService, never()).ingest(any());
    }

    @Test
    void rejectsAnInvalidEventWithoutRequeue() {
        doThrow(new InvalidAlertEventException("alertType inconnu")).when(ingestService).ingest(any());

        assertThatThrownBy(() -> listener.onMessage(json("{\"eventId\":\"evt-1\"}")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasMessageContaining("alertType inconnu");
    }

    @Test
    void doesNotSwallowTransientErrors() {
        // ex. base indisponible : l erreur remonte pour que Spring reessaie, puis envoie en dead-letter
        doThrow(new IllegalStateException("base indisponible")).when(ingestService).ingest(any());

        assertThatThrownBy(() -> listener.onMessage(json("{\"eventId\":\"evt-1\"}")))
                .isInstanceOf(IllegalStateException.class);
    }
}
