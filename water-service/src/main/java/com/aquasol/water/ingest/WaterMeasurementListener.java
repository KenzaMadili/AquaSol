package com.aquasol.water.ingest;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ecoute la queue du Water Service (liee a simulation.exchange / simulation.water).
 * On lit le corps JSON nous-memes : cela ne depend pas du convertisseur configure cote Simulation Service
 * (on ignore volontairement son en-tete __TypeId__).
 * Un message illisible ou incoherent est rejete sans etre remis dans la queue (pas de boucle infinie).
 */
@Component
public class WaterMeasurementListener {

    private final JsonMapper jsonMapper;
    private final WaterIngestService ingestService;

    public WaterMeasurementListener(JsonMapper jsonMapper, WaterIngestService ingestService) {
        this.jsonMapper = jsonMapper;
        this.ingestService = ingestService;
    }

    @RabbitListener(queues = "${water.queue}")
    public void onMessage(Message message) {
        WaterMessage water;
        try {
            water = jsonMapper.readValue(message.getBody(), WaterMessage.class);
        } catch (JacksonException e) {
            throw new AmqpRejectAndDontRequeueException("Message JSON illisible", e);
        }
        try {
            ingestService.ingest(water);
        } catch (InvalidWaterMessageException e) {
            throw new AmqpRejectAndDontRequeueException("Message d'eau invalide : " + e.getMessage(), e);
        }
    }
}
