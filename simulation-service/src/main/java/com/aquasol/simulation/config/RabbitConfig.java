
package com.aquasol.simulation.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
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
    public static final String SOLAR_ROUTING_KEY = "simulation.solar";
    public static final String SOLAR_DEBUG_QUEUE = "simulation.solar.debug";
    public static final String SOIL_ROUTING_KEY = "simulation.soil";
    public static final String SOIL_DEBUG_QUEUE = "simulation.soil.debug";
    public static final String WEATHER_ROUTING_KEY = "simulation.weather";
    public static final String WEATHER_DEBUG_QUEUE = "simulation.weather.debug";
    // Messages recus de l'irrigation-service (pompe d'irrigation demarree / arretee)
    public static final String IRRIGATION_STARTED_KEY = "irrigation.started";
    public static final String IRRIGATION_STOPPED_KEY = "irrigation.stopped";
    public static final String IRRIGATION_COMMANDS_QUEUE = "simulation.irrigation-commands";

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

    @Bean
    public Queue solarDebugQueue() {
        return debugQueue(SOLAR_DEBUG_QUEUE);
    }

    @Bean
    public Binding solarDebugBinding() {
        return BindingBuilder
                .bind(solarDebugQueue())
                .to(simulationExchange())
                .with(SOLAR_ROUTING_KEY);
    }

    @Bean
    public Queue soilDebugQueue() {
        return debugQueue(SOIL_DEBUG_QUEUE);
    }

    @Bean
    public Binding soilDebugBinding() {
        return BindingBuilder.bind(soilDebugQueue())
                .to(simulationExchange())
                .with(SOIL_ROUTING_KEY);
    }

    @Bean
    public Queue weatherDebugQueue() {
        return debugQueue(WEATHER_DEBUG_QUEUE);
    }

    @Bean
    public Binding weatherDebugBinding() {
        return BindingBuilder.bind(weatherDebugQueue())
                .to(simulationExchange())
                .with(WEATHER_ROUTING_KEY);
    }

    @Bean
    public Queue irrigationCommandsQueue() {
        return QueueBuilder.durable(IRRIGATION_COMMANDS_QUEUE).build();
    }

    @Bean
    public Binding irrigationStartedBinding() {
        return BindingBuilder.bind(irrigationCommandsQueue()).to(simulationExchange()).with(IRRIGATION_STARTED_KEY);
    }

    @Bean
    public Binding irrigationStoppedBinding() {
        return BindingBuilder.bind(irrigationCommandsQueue()).to(simulationExchange()).with(IRRIGATION_STOPPED_KEY);
    }

    @Bean
    public JacksonJsonMessageConverter jacksonJsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    private Queue debugQueue(String name) {
        return QueueBuilder.durable(name)
                .ttl(60_000)
                .maxLength(100)
                .build();
    }
}
