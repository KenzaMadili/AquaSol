package com.aquasol.notification.ingest;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ecoute la queue du Notification Service (liee a alerts.exchange / alert.#).
 * On lit le corps JSON nous-memes, comme les autres services : ca ne depend pas du convertisseur du producteur.
 * Un evenement illisible ou invalide est rejete SANS remise dans la queue : il part en dead-letter queue
 * (pas de boucle infinie, et rien n est perdu). Une erreur transitoire (ex. base indisponible) remonte telle
 * quelle : Spring reessaie 3 fois (voir application.yml) puis rejette vers la dead-letter queue.
 */
@Component
public class AlertEventListener {

    private final JsonMapper jsonMapper;
    private final AlertIngestService ingestService;

    public AlertEventListener(JsonMapper jsonMapper, AlertIngestService ingestService) {
        this.jsonMapper = jsonMapper;
        this.ingestService = ingestService;
    }

    @RabbitListener(queues = "${alerts.queue}")
    public void onMessage(Message message) {
        AlertEventDTO event;
        try {
            event = jsonMapper.readValue(message.getBody(), AlertEventDTO.class);
        } catch (JacksonException e) {
            throw new AmqpRejectAndDontRequeueException("Evenement JSON illisible", e);
        }
        try {
            ingestService.ingest(event);
        } catch (InvalidAlertEventException e) {
            throw new AmqpRejectAndDontRequeueException("Evenement d alerte invalide : " + e.getMessage(), e);
        }
    }
}
