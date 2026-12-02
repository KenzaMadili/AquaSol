package com.aquasol.water.alert;

import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/** Publie les alertes métier dans le contrat partagé du Notification Service. */
@Component
public class AlertEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(AlertEventPublisher.class);
    private final RabbitTemplate rabbit;
    private final JsonMapper mapper;
    private final String exchange;

    public AlertEventPublisher(RabbitTemplate rabbit, JsonMapper mapper,
            @Value("${alerts.exchange:alerts.exchange}") String exchange) {
        this.rabbit = rabbit;
        this.mapper = mapper;
        this.exchange = exchange;
    }

    public void publish(Long farmId, String eventId, String type, String severity, String message,
                        Instant occurredAt, Map<String, String> metadata) {
        if (farmId == null) return;
        try {
            byte[] body = mapper.writeValueAsBytes(Map.of(
                    "eventId", eventId, "farmId", farmId, "sourceService", "water-service",
                    "alertType", type, "severity", severity, "message", message,
                    "occurredAt", occurredAt.toString(), "metadata", metadata == null ? Map.of() : metadata));
            rabbit.send(exchange, "alert.water." + type.toLowerCase(),
                    MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish {} alert for farm {}", type, farmId, exception);
        }
    }
}
