package com.aquasol.simulation.weather.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the exchange and a local queue for development/testing.
 * The Weather Service should bind its own queue to the same exchange and routing key.
 */
@Configuration
public class RabbitMQConfig {

    public static final String WEATHER_EXCHANGE = "aquasol.weather.exchange";
    public static final String WEATHER_ROUTING_KEY = "weather.updated";
    public static final String SIMULATION_WEATHER_QUEUE = "aquasol.simulation.weather.generated";

    @Bean
    public TopicExchange weatherExchange() {
        return new TopicExchange(WEATHER_EXCHANGE, true, false);
    }

    @Bean
    public Queue simulationWeatherQueue() {
        return new Queue(SIMULATION_WEATHER_QUEUE, true);
    }

    @Bean
    public Binding simulationWeatherBinding(Queue simulationWeatherQueue,
                                            TopicExchange weatherExchange) {
        return BindingBuilder.bind(simulationWeatherQueue)
                .to(weatherExchange)
                .with(WEATHER_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
