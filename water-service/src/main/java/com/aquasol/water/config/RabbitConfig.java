package com.aquasol.water.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Le Water Service declare SA PROPRE queue et la lie a l'exchange du Simulation Service
 * (topic, durable) avec la cle simulation.water.
 */
@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange simulationExchange(@Value("${water.exchange}") String name) {
        return new TopicExchange(name, true, false);
    }

    @Bean
    public Queue waterQueue(@Value("${water.queue}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Binding waterBinding(Queue waterQueue, TopicExchange simulationExchange,
                                @Value("${water.routing-key}") String routingKey) {
        return BindingBuilder.bind(waterQueue).to(simulationExchange).with(routingKey);
    }
}
