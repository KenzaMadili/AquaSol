package com.aquasol.simulation.water;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Declenche periodiquement la simulation et la publication. */
@Component
public class WaterScheduler {

    private static final Logger log = LoggerFactory.getLogger(WaterScheduler.class);

    private final WaterSimulator simulator;
    private final WaterEventPublisher publisher;

    public WaterScheduler(WaterSimulator simulator, WaterEventPublisher publisher) {
        this.simulator = simulator;
        this.publisher = publisher;
    }

    @Scheduled(fixedRateString = "${simulation.water.tick-interval-ms:5000}")
    public void tick() {
        WaterReading reading = simulator.tick();
        try {
            publisher.publish(reading);
            log.info("Eau publiee : niveau={} L ({} %), conso={} L/h",
                    reading.levelLiters(), reading.levelPercent(), reading.consumptionLitersPerHour());
        } catch (AmqpException e) {
            // L'API REST reste utilisable meme si RabbitMQ est indisponible.
            log.warn("Publication RabbitMQ impossible : {}", e.getMessage());
        }
    }
}
