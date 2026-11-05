package com.aquasol.simulation.soil.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the soil exchange and a local queue for development/testing.
 * The Soil Service should bind its own queue to the same exchange and routing key.
 * The JSON message converter is shared and declared in the weather RabbitMQConfig.
 */
@Configuration
public class SoilRabbitMQConfig {

    public static final String SOIL_EXCHANGE = "aquasol.soil.exchange";
    public static final String SOIL_MOISTURE_ROUTING_KEY = "soil.moisture.updated";
    public static final String SIMULATION_SOIL_QUEUE = "aquasol.simulation.soil.generated";

    @Bean
    public TopicExchange soilExchange() {
        return new TopicExchange(SOIL_EXCHANGE, true, false);
    }

    @Bean
    public Queue simulationSoilQueue() {
        return new Queue(SIMULATION_SOIL_QUEUE, true);
    }

    @Bean
    public Binding simulationSoilBinding() {
        return BindingBuilder.bind(simulationSoilQueue())
                .to(soilExchange())
                .with(SOIL_MOISTURE_ROUTING_KEY);
    }
}
