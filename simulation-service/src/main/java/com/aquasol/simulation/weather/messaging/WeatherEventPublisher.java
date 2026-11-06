package com.aquasol.simulation.weather.messaging;

import com.aquasol.simulation.weather.dto.WeatherEventDTO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class WeatherEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public WeatherEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(WeatherEventDTO event) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.WEATHER_EXCHANGE,
                RabbitMQConfig.WEATHER_ROUTING_KEY,
                event
        );
    }
}
