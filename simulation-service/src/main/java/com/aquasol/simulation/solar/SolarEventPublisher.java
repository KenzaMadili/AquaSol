package com.aquasol.simulation.solar;

import com.aquasol.simulation.config.RabbitConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class SolarEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public SolarEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(SolarReading reading) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE,
                RabbitConfig.SOLAR_ROUTING_KEY,
                reading);
    }
}
