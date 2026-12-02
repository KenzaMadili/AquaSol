package com.aquasol.solar.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    @Bean
    TopicExchange simulationExchange(@Value("${solar.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    TopicExchange alertsExchange(@Value("${alerts.exchange:alerts.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    Queue solarMeasurementsQueue(@Value("${solar.queue}") String queue) {
        return QueueBuilder.durable(queue).build();
    }

    @Bean
    Binding solarMeasurementsBinding(Queue solarMeasurementsQueue,
                                     @Qualifier("simulationExchange") TopicExchange simulationExchange,
                                     @Value("${solar.routing-key}") String routingKey) {
        return BindingBuilder.bind(solarMeasurementsQueue).to(simulationExchange).with(routingKey);
    }
}
