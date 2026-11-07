package com.aquasol.simulation.weather.messaging;

import com.aquasol.simulation.weather.dto.WeatherEventDTO;
import com.aquasol.simulation.config.RabbitConfig;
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
                RabbitConfig.EXCHANGE,
                RabbitConfig.WEATHER_ROUTING_KEY,
                event
        );
    }
}
