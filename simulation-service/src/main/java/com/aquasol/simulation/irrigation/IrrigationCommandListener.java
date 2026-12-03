package com.aquasol.simulation.irrigation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.aquasol.simulation.config.RabbitConfig;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Recoit les demarrages et arrets de pompe publies par l'irrigation-service. */
@Component
public class IrrigationCommandListener {

    private static final Logger log = LoggerFactory.getLogger(IrrigationCommandListener.class);

    private final ActiveIrrigations active;
    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public IrrigationCommandListener(ActiveIrrigations active) {
        this.active = active;
    }

    @RabbitListener(queues = RabbitConfig.IRRIGATION_COMMANDS_QUEUE)
    public void onMessage(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        IrrigationCommand command;
        try {
            command = mapper.readValue(message.getBody(), IrrigationCommand.class);
        } catch (JacksonException exception) {
            throw new AmqpRejectAndDontRequeueException("Invalid irrigation command", exception);
        }
        handle(routingKey, command);
    }

    void handle(String routingKey, IrrigationCommand command) {
        try {
            if (RabbitConfig.IRRIGATION_STARTED_KEY.equals(routingKey)) {
                active.start(command);
                log.info("Irrigation {} started on parcel {} ({} L/min)",
                        command.irrigationId(), command.parcelId(), command.flowLitersPerMinute());
            } else if (RabbitConfig.IRRIGATION_STOPPED_KEY.equals(routingKey)) {
                active.stop(command.irrigationId());
                log.info("Irrigation {} stopped", command.irrigationId());
            }
        } catch (IllegalArgumentException exception) {
            throw new AmqpRejectAndDontRequeueException(exception.getMessage(), exception);
        }
    }
}
