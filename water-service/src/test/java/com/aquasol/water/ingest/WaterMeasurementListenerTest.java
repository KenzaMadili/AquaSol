package com.aquasol.water.ingest;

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
class WaterMeasurementListenerTest {

    @Mock
    private WaterIngestService ingestService;

    private WaterMeasurementListener listener;

    @BeforeEach
    void setUp() {
        listener = new WaterMeasurementListener(JsonMapper.builder().build(), ingestService);
    }

    private static Message json(String body) {
        return new Message(body.getBytes(UTF_8));
    }

    @Test
    void parsesSimulationMessageAndIgnoresUnknownFields() {
        listener.onMessage(json("""
                {"tankId":"tank-1","timestamp":"2026-11-12T08:00:00Z","capacityLiters":1000.0,
                 "levelLiters":500.0,"levelPercent":50.0,"availableLiters":400.0,
                 "consumptionLitersPerHour":30.0,"champInconnu":"x"}"""));

        ArgumentCaptor<WaterMessage> captor = ArgumentCaptor.forClass(WaterMessage.class);
        verify(ingestService).ingest(captor.capture());
        assertThat(captor.getValue().tankId()).isEqualTo("tank-1");
        assertThat(captor.getValue().timestamp()).isEqualTo(Instant.parse("2026-11-12T08:00:00Z"));
        assertThat(captor.getValue().availableLiters()).isEqualTo(400.0);
    }

    @Test
    void rejectsUnreadableJsonWithoutRequeue() {
        assertThatThrownBy(() -> listener.onMessage(json("pas du json")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verify(ingestService, never()).ingest(any());
    }

    @Test
    void rejectsInvalidMeasurementWithoutRequeue() {
        doThrow(new InvalidWaterMessageException("incoherent")).when(ingestService).ingest(any());

        assertThatThrownBy(() -> listener.onMessage(json("""
                {"tankId":"t","timestamp":"2026-11-12T08:00:00Z","capacityLiters":1.0,
                 "levelLiters":1.0,"levelPercent":100.0,"availableLiters":1.0,"consumptionLitersPerHour":0.0}""")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }
}
