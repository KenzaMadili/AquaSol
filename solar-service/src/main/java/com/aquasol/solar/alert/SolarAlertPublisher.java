package com.aquasol.solar.alert;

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

@Component
public class SolarAlertPublisher {
    private static final Logger log = LoggerFactory.getLogger(SolarAlertPublisher.class);
    private final RabbitTemplate rabbit;
    private final JsonMapper mapper;
    private final String exchange;

    public SolarAlertPublisher(RabbitTemplate rabbit, JsonMapper mapper,
            @Value("${alerts.exchange:alerts.exchange}") String exchange) {
        this.rabbit = rabbit; this.mapper = mapper; this.exchange = exchange;
    }

    public void publish(Long farmId, String installationId, String type, String severity, String message,
                        Instant at, Map<String, String> metadata) {
        if (farmId == null) return;
        try {
            String eventId = "solar:" + installationId + ":" + type + ":" + at.toString().substring(0, 10);
            byte[] body = mapper.writeValueAsBytes(Map.of("eventId", eventId, "farmId", farmId,
                    "sourceService", "solar-service", "alertType", type, "severity", severity,
                    "message", message, "occurredAt", at.toString(), "metadata", metadata));
            rabbit.send(exchange, "alert.solar." + type.toLowerCase(), MessageBuilder.withBody(body)
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish solar alert {} for installation {}", type, installationId, exception);
        }
    }
}
