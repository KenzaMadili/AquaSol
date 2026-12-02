package com.aquasol.farm.alerts;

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
public class FarmAlertPublisher {
    private static final Logger log = LoggerFactory.getLogger(FarmAlertPublisher.class);
    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;
    private final String exchange;

    public FarmAlertPublisher(RabbitTemplate rabbit, ObjectMapper mapper,
            @Value("${alerts.exchange:alerts.exchange}") String exchange) {
        this.rabbit = rabbit; this.mapper = mapper; this.exchange = exchange;
    }

    public void publish(Long farmId, String eventId, String type, String severity, String message,
                        Map<String, String> metadata) {
        try {
            byte[] body = mapper.writeValueAsBytes(Map.of("eventId", eventId, "farmId", farmId,
                    "sourceService", "farm-service", "alertType", type, "severity", severity,
                    "message", message, "occurredAt", Instant.now().toString(), "metadata", metadata));
            rabbit.send(exchange, "alert.farm." + type.toLowerCase(), MessageBuilder.withBody(body)
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish farm alert {} for farm {}", type, farmId, exception);
        }
    }
}
