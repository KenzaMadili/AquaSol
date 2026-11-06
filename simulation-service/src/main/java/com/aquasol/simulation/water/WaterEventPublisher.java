package com.aquasol.simulation.water;

import com.aquasol.simulation.config.RabbitConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Publie les mesures d'eau sur RabbitMQ (exchange simulation.exchange, cle simulation.water). */
@Component
public class WaterEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public WaterEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(WaterReading reading) {
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.WATER_ROUTING_KEY, reading);
    }
}
