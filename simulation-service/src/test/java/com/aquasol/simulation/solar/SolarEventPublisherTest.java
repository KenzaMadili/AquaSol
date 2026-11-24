package com.aquasol.simulation.solar;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Instant;

import com.aquasol.simulation.config.RabbitConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class SolarEventPublisherTest {

    @Test
    void publishesOnSharedSimulationExchangeAndSolarRoutingKey() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        SolarEventPublisher publisher = new SolarEventPublisher(rabbitTemplate);
        SolarReading reading = new SolarReading("solar-1", 42L, 4_000, 1_000,
                Instant.parse("2026-11-07T12:00:00Z"));

        publisher.publish(reading);

        verify(rabbitTemplate).convertAndSend(
                RabbitConfig.EXCHANGE, RabbitConfig.SOLAR_ROUTING_KEY, reading);
    }
}
