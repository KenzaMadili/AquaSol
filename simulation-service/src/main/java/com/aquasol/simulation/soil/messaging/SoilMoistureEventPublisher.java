package com.aquasol.simulation.soil.messaging;

import com.aquasol.simulation.soil.dto.SoilMoistureEventDTO;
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
                SoilRabbitMQConfig.SOIL_EXCHANGE,
                SoilRabbitMQConfig.SOIL_MOISTURE_ROUTING_KEY,
                event
        );
    }
}