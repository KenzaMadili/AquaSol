package com.aquasol.simulation.solar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SolarScheduler {

    private static final Logger log = LoggerFactory.getLogger(SolarScheduler.class);

    private final SolarSimulator simulator;
    private final SolarEventPublisher publisher;

    public SolarScheduler(SolarSimulator simulator, SolarEventPublisher publisher) {
        this.simulator = simulator;
        this.publisher = publisher;
    }

    @Scheduled(fixedRateString = "${simulation.solar.tick-interval-ms:5000}")
    public void tick() {
        SolarReading reading = simulator.tick();
        try {
            publisher.publish(reading);
            log.info("Solar production published: {} W, {} Wh available",
                    reading.powerWatts(), reading.availableEnergyWh());
        } catch (AmqpException e) {
            log.warn("Could not publish solar production to RabbitMQ: {}", e.getMessage());
        }
    }
}
