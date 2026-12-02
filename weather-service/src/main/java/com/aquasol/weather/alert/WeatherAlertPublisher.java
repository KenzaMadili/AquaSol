package com.aquasol.weather.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

@Component
public class WeatherAlertPublisher {
    private static final Logger log = LoggerFactory.getLogger(WeatherAlertPublisher.class);
    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;
    private final String exchange;

    public WeatherAlertPublisher(RabbitTemplate rabbit, ObjectMapper mapper,
            @Value("${alerts.exchange:alerts.exchange}") String exchange) {
        this.rabbit = rabbit; this.mapper = mapper; this.exchange = exchange;
    }

    public void publish(long farmId, String type, String severity, String message, Instant at,
                        Map<String, String> metadata) {
        try {
            String eventId = "weather:" + farmId + ":" + type + ":" + at.toString().substring(0, 10);
            byte[] body = mapper.writeValueAsBytes(Map.of("eventId", eventId, "farmId", farmId,
                    "sourceService", "weather-service", "alertType", type, "severity", severity,
                    "message", message, "occurredAt", at.toString(), "metadata", metadata));
            rabbit.send(exchange, "alert.weather." + type.toLowerCase(), MessageBuilder.withBody(body)
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish weather alert {} for farm {}", type, farmId, exception);
        }
    }
}
