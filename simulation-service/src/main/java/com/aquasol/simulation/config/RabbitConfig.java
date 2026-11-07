
package com.aquasol.simulation.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ configuration for the Simulation Service.
 *
 * Exchange: simulation.exchange
 * Routing keys:
 * - simulation.water
 * - simulation.solar
 * - simulation.weather
 * - simulation.soil
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "simulation.exchange";
    public static final String WATER_ROUTING_KEY = "simulation.water";
    public static final String WATER_DEBUG_QUEUE = "simulation.water.debug";

    @Bean
    public TopicExchange simulationExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue waterDebugQueue() {
        return QueueBuilder.durable(WATER_DEBUG_QUEUE)
                .ttl(60_000)
                .maxLength(100)
                .build();
    }

    @Bean
    public Binding waterDebugBinding() {
        return BindingBuilder
                .bind(waterDebugQueue())
                .to(simulationExchange())
                .with(WATER_ROUTING_KEY);
    }
}
