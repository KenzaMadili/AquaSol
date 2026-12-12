package com.aquasol.simulation.water;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Instant;

import com.aquasol.simulation.config.RabbitConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class WaterEventPublisherTest {

    @Test
    void publishesReadingOnExpectedExchangeAndRoutingKey() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        WaterEventPublisher publisher = new WaterEventPublisher(rabbitTemplate);
        WaterReading reading = new WaterReading(
                "tank-1", Instant.parse("2026-11-04T10:15:00Z"), 10_000, 6420.5, 64.2, 5420.5, 180.3);

        publisher.publish(reading);

        verify(rabbitTemplate).convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.WATER_ROUTING_KEY, reading);
    }
}
