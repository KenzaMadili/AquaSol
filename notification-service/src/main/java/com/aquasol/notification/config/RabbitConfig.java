package com.aquasol.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologie RabbitMQ du Notification Service.
 * Les services producteurs publient sur alerts.exchange (topic) avec la cle alert.<service>.<type>.
 * Le Notification Service declare SA queue, liee a alert.#. Un message rejete (invalide, ou erreur
 * persistante apres les essais) est envoye vers la dead-letter queue pour analyse : il n est jamais perdu
 * silencieusement ni rejoue en boucle.
 */
@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange alertsExchange(@Value("${alerts.exchange}") String name) {
        return new TopicExchange(name, true, false);
    }

    @Bean
    public DirectExchange alertsDeadLetterExchange(@Value("${alerts.dead-letter-exchange}") String name) {
        return new DirectExchange(name, true, false);
    }

    @Bean
    public Queue alertsQueue(@Value("${alerts.queue}") String name,
                             @Value("${alerts.dead-letter-exchange}") String deadLetterExchange,
                             @Value("${alerts.dead-letter-queue}") String deadLetterQueue) {
        return QueueBuilder.durable(name)
                .deadLetterExchange(deadLetterExchange)
                .deadLetterRoutingKey(deadLetterQueue)
                .build();
    }

    @Bean
    public Queue alertsDeadLetterQueue(@Value("${alerts.dead-letter-queue}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Binding alertsBinding(@Qualifier("alertsQueue") Queue alertsQueue,
                                 @Qualifier("alertsExchange") TopicExchange alertsExchange,
                                 @Value("${alerts.routing-key}") String routingKey) {
        return BindingBuilder.bind(alertsQueue).to(alertsExchange).with(routingKey);
    }

    @Bean
    public Binding alertsDeadLetterBinding(@Qualifier("alertsDeadLetterQueue") Queue deadLetterQueue,
                                           @Qualifier("alertsDeadLetterExchange") DirectExchange deadLetterExchange,
                                           @Value("${alerts.dead-letter-queue}") String routingKey) {
        return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(routingKey);
    }
}
