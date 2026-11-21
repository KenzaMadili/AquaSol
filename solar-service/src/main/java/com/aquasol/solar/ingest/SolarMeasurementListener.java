package com.aquasol.solar.ingest;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class SolarMeasurementListener {
    private final JsonMapper jsonMapper;
    private final SolarIngestService ingestService;

    public SolarMeasurementListener(JsonMapper jsonMapper, SolarIngestService ingestService) {
        this.jsonMapper = jsonMapper;
        this.ingestService = ingestService;
    }

    @RabbitListener(queues = "${solar.queue}")
    public void onMessage(Message message) {
        SolarSimulatorEvent event;
        try {
            event = jsonMapper.readValue(message.getBody(), SolarSimulatorEvent.class);
        } catch (JacksonException exception) {
            throw new AmqpRejectAndDontRequeueException("Solar event JSON is invalid", exception);
        }
        try {
            ingestService.ingest(event);
        } catch (InvalidSolarEventException exception) {
            throw new AmqpRejectAndDontRequeueException("Solar event is invalid: " + exception.getMessage(), exception);
        }
    }
}
