package com.aquasol.simulation.soil.messaging;

import com.aquasol.simulation.soil.dto.SoilMoistureEventDTO;
import com.aquasol.simulation.config.RabbitConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class SoilMoistureEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public SoilMoistureEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(SoilMoistureEventDTO event) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE,
                RabbitConfig.SOIL_ROUTING_KEY,
                event
        );
    }
}
