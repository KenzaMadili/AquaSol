package com.aquasol.simulation.irrigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

class IrrigationCommandListenerTest {

    private final ActiveIrrigations active = new ActiveIrrigations();
    private final IrrigationCommandListener listener = new IrrigationCommandListener(active);

    private static Message message(String routingKey, String json) {
        MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey(routingKey);
        return new Message(json.getBytes(StandardCharsets.UTF_8), properties);
    }

    @Test
    void startThenStopAnIrrigation() {
        listener.onMessage(message("irrigation.started",
                "{\"irrigationId\":7,\"farmId\":1,\"parcelId\":2,\"flowLitersPerMinute\":10.0}"));

        assertTrue(active.isIrrigating(2L));
        assertFalse(active.isIrrigating(3L));
        assertEquals(600.0, active.totalFlowLitersPerHour(), 0.001);

        listener.onMessage(message("irrigation.stopped", "{\"irrigationId\":7}"));

        assertFalse(active.isIrrigating(2L));
        assertEquals(0, active.count());
    }

    @Test
    void readsTheSoilGainOfTheParcelWhenProvided() {
        listener.onMessage(message("irrigation.started",
                "{\"irrigationId\":9,\"farmId\":1,\"parcelId\":5,\"flowLitersPerMinute\":10.0,\"soilGainPercentPerHour\":2.5}"));
        listener.onMessage(message("irrigation.started",
                "{\"irrigationId\":10,\"farmId\":1,\"parcelId\":6,\"flowLitersPerMinute\":10.0}"));

        assertEquals(2.5, active.soilGainFor(5L), 0.001);
        assertEquals(null, active.soilGainFor(6L)); // pas de vitesse fournie : vitesse par defaut du simulateur
        assertEquals(null, active.soilGainFor(7L)); // parcelle non arrosee
    }

    @Test
    void stoppingAnUnknownIrrigationIsHarmless() {
        listener.onMessage(message("irrigation.stopped", "{\"irrigationId\":99}"));

        assertEquals(0, active.count());
    }

    @Test
    void invalidMessagesAreRejectedWithoutRetryLoop() {
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> listener.onMessage(message("irrigation.started", "not json")));
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> listener.onMessage(message("irrigation.started", "{\"irrigationId\":7}")));
    }

    @Test
    void unknownFieldsAreIgnored() {
        listener.onMessage(message("irrigation.started",
                "{\"irrigationId\":8,\"farmId\":1,\"parcelId\":4,\"flowLitersPerMinute\":5,\"extra\":true}"));

        assertTrue(active.isIrrigating(4L));
    }
}
