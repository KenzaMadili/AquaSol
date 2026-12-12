package com.aquasol.weather.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AlertRabbitConfig {
    @Bean
    public TopicExchange alertsExchange(@Value("${alerts.exchange:alerts.exchange}") String name) {
        return new TopicExchange(name, true, false);
    }
}
