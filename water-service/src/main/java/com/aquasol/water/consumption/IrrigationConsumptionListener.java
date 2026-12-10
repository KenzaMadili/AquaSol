package com.aquasol.water.consumption;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class IrrigationConsumptionListener {
    private final JsonMapper mapper;
    private final IrrigationConsumptionSyncService service;
    public IrrigationConsumptionListener(JsonMapper mapper, IrrigationConsumptionSyncService service) { this.mapper = mapper; this.service = service; }
    @RabbitListener(queues = "${water.irrigation-consumption-queue:water.irrigation-consumption}")
    public void onMessage(Message message) {
        try { service.synchronize(mapper.readValue(message.getBody(), IrrigationConsumptionEvent.class)); }
        catch (JacksonException ex) { throw new org.springframework.amqp.AmqpRejectAndDontRequeueException("Invalid irrigation consumption event", ex); }
    }
}
