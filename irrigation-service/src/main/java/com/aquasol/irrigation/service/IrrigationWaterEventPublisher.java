package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.util.Map;

@Component
public class IrrigationWaterEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(IrrigationWaterEventPublisher.class);
    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;
    private final String exchange;
    private final String alertsExchange;
    public IrrigationWaterEventPublisher(RabbitTemplate rabbit, ObjectMapper mapper,
            @Value("${irrigation.events.exchange:simulation.exchange}") String exchange,
            @Value("${alerts.exchange:alerts.exchange}") String alertsExchange) {
        this.rabbit = rabbit; this.mapper = mapper; this.exchange = exchange; this.alertsExchange = alertsExchange;
    }
    public void publishCompleted(Irrigation irrigation) {
        try {
            byte[] body = mapper.writeValueAsBytes(Map.of(
                    "irrigationId", irrigation.getId(), "farmId", irrigation.getFarmId(),
                    "startedAt", irrigation.getStartedAt().toInstant(ZoneOffset.UTC).toString(),
                    "stoppedAt", irrigation.getStoppedAt().toInstant(ZoneOffset.UTC).toString()));
            Message message = MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build();
            rabbit.send(exchange, "irrigation.completed", message);
            if (irrigation.getStatus() == IrrigationStatus.COMPLETED) {
                publishAlert(irrigation, "IRRIGATION_COMPLETED", "INFO", "Irrigation completed for parcel "
                        + irrigation.getParcelId() + ".");
            }
        } catch (Exception exception) {
            log.error("Could not publish irrigation consumption event for irrigation {}", irrigation.getId(), exception);
        }
    }

    /**
     * Sol trop sec sur une parcelle. eventId par parcelle et par heure : le Notification Service
     * ignore les doublons, donc l'agriculteur recoit au plus une alerte par heure et par parcelle.
     */
    public void publishSoilTooDry(Long farmId, Long parcelId, String parcelName, double moisturePercent,
                                  double thresholdPercent, java.time.Instant measuredAt) {
        try {
            String hour = measuredAt.truncatedTo(java.time.temporal.ChronoUnit.HOURS).toString();
            String name = parcelName == null || parcelName.isBlank() ? "parcel " + parcelId : parcelName;
            byte[] body = mapper.writeValueAsBytes(Map.of(
                    "eventId", "soil:" + parcelId + ":" + hour, "farmId", farmId,
                    "sourceService", "irrigation-service", "alertType", "SOIL_TOO_DRY", "severity", "HIGH",
                    "message", "Soil too dry on " + name + ": " + moisturePercent + " % (threshold "
                            + thresholdPercent + " %). An irrigation recommendation is available.",
                    "occurredAt", measuredAt.toString(),
                    "metadata", Map.of("parcelId", parcelId.toString(),
                            "moisturePercent", String.valueOf(moisturePercent),
                            "thresholdPercent", String.valueOf(thresholdPercent))));
            rabbit.send(alertsExchange, "alert.irrigation.soil_too_dry",
                    MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish dry soil alert for parcel {}", parcelId, exception);
        }
    }

    /** Pompe demarree : le simulateur retire ce debit de la cuve et humidifie la parcelle. */
    public void publishPumpStarted(Irrigation irrigation, double flowLitersPerMinute) {
        try {
            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("irrigationId", irrigation.getId());
            payload.put("farmId", irrigation.getFarmId());
            payload.put("parcelId", irrigation.getParcelId());
            payload.put("flowLitersPerMinute", flowLitersPerMinute);
            if (irrigation.getSoilGainPercentPerHour() != null) {
                // Remontee d'humidite propre a cette parcelle (surface et culture), en points par heure
                payload.put("soilGainPercentPerHour", irrigation.getSoilGainPercentPerHour());
            }
            byte[] body = mapper.writeValueAsBytes(payload);
            Message message = MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build();
            rabbit.send(exchange, "irrigation.started", message);
        } catch (Exception exception) {
            log.error("Could not publish pump start for irrigation {}", irrigation.getId(), exception);
        }
    }

    /** Pompe arretee : le simulateur cesse de retirer de l'eau pour cette irrigation. */
    public void publishPumpStopped(Long irrigationId) {
        try {
            byte[] body = mapper.writeValueAsBytes(Map.of("irrigationId", irrigationId));
            Message message = MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build();
            rabbit.send(exchange, "irrigation.stopped", message);
        } catch (Exception exception) {
            log.error("Could not publish pump stop for irrigation {}", irrigationId, exception);
        }
    }

    public void publishStartFailure(Long farmId, Long parcelId, Long irrigationId, String reason) {
        try {
            String eventId = "irrigation:start-failed:" + (irrigationId == null ? farmId + ":" + parcelId : irrigationId);
            byte[] body = mapper.writeValueAsBytes(Map.of("eventId", eventId, "farmId", farmId,
                    "sourceService", "irrigation-service", "alertType", "IRRIGATION_FAILED_TO_START",
                    "severity", "HIGH", "message", "Irrigation failed to start for parcel " + parcelId + ".",
                    "occurredAt", java.time.Instant.now().toString(), "metadata", Map.of("reason", reason == null ? "unknown" : reason)));
            rabbit.send(alertsExchange, "alert.irrigation.irrigation_failed_to_start",
                    MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish irrigation start failure for farm {} parcel {}", farmId, parcelId, exception);
        }
    }

    public void publishScheduleFailure(Long farmId, Long parcelId, Long scheduleId, String reason,
                                       java.time.Instant occurredAt) {
        try {
            String eventId = "irrigation:schedule:" + scheduleId + ":failed";
            byte[] body = mapper.writeValueAsBytes(Map.of("eventId", eventId, "farmId", farmId,
                    "sourceService", "irrigation-service", "alertType", "IRRIGATION_FAILED_TO_START",
                    "severity", "HIGH", "message", "Scheduled irrigation failed to start for parcel " + parcelId + ".",
                    "occurredAt", occurredAt.toString(), "metadata", Map.of("scheduleId", scheduleId.toString(),
                            "parcelId", parcelId.toString(), "reason", reason == null ? "unknown" : reason)));
            rabbit.send(alertsExchange, "alert.irrigation.irrigation_failed_to_start",
                    MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish failed schedule alert {}", scheduleId, exception);
        }
    }

    public void publishInsufficientWater(Long farmId, Long parcelId, Integer durationMinutes,
                                         double availableLiters, double requiredLiters) {
        try {
            String eventId = "irrigation:insufficient-water:" + farmId + ":" + parcelId + ":" + durationMinutes
                    + ":" + java.time.LocalDate.now();
            byte[] body = mapper.writeValueAsBytes(Map.of("eventId", eventId, "farmId", farmId,
                    "sourceService", "irrigation-service", "alertType", "INSUFFICIENT_WATER_FOR_IRRIGATION",
                    "severity", "HIGH", "message", "Available water is insufficient for the planned irrigation of parcel " + parcelId + ".",
                    "occurredAt", java.time.Instant.now().toString(), "metadata", Map.of(
                            "parcelId", parcelId.toString(), "durationMinutes", durationMinutes.toString(),
                            "availableLiters", Double.toString(availableLiters),
                            "requiredLiters", Double.toString(requiredLiters))));
            rabbit.send(alertsExchange, "alert.irrigation.insufficient_water_for_irrigation",
                    MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish insufficient water alert for farm {} parcel {}", farmId, parcelId, exception);
        }
    }

    public void publishInterrupted(Irrigation irrigation, String reason) {
        try {
            String eventId = "irrigation:" + irrigation.getId() + ":interrupted";
            byte[] body = mapper.writeValueAsBytes(Map.of("eventId", eventId, "farmId", irrigation.getFarmId(),
                    "sourceService", "irrigation-service", "alertType", "IRRIGATION_INTERRUPTED",
                    "severity", "HIGH", "message", "Irrigation was interrupted unexpectedly on parcel " + irrigation.getParcelId() + ".",
                    "occurredAt", java.time.Instant.now().toString(), "metadata", Map.of(
                            "irrigationId", irrigation.getId().toString(), "parcelId", irrigation.getParcelId().toString(),
                            "reason", reason == null ? "unknown" : reason)));
            rabbit.send(alertsExchange, "alert.irrigation.irrigation_interrupted",
                    MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
        } catch (Exception exception) {
            log.error("Could not publish interruption alert for irrigation {}", irrigation.getId(), exception);
        }
    }

    private void publishAlert(Irrigation irrigation, String type, String severity, String text) throws Exception {
        String eventId = "irrigation:" + irrigation.getId() + ":" + type;
        byte[] body = mapper.writeValueAsBytes(Map.of("eventId", eventId, "farmId", irrigation.getFarmId(),
                "sourceService", "irrigation-service", "alertType", type, "severity", severity,
                "message", text, "occurredAt", irrigation.getStoppedAt().toInstant(ZoneOffset.UTC).toString(),
                "metadata", Map.of("irrigationId", irrigation.getId().toString(),
                        "parcelId", irrigation.getParcelId().toString())));
        rabbit.send(alertsExchange, "alert.irrigation." + type.toLowerCase(),
                MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build());
    }
}
