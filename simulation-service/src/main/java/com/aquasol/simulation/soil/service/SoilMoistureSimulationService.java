package com.aquasol.simulation.soil.service;

import com.aquasol.simulation.irrigation.ActiveIrrigations;
import org.springframework.beans.factory.annotation.Autowired;
import com.aquasol.simulation.soil.dto.SoilMoistureEventDTO;
import com.aquasol.simulation.soil.generator.SoilMoistureGenerator;
import com.aquasol.simulation.soil.messaging.SoilMoistureEventPublisher;
import com.aquasol.simulation.soil.model.SoilMoistureReading;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SoilMoistureSimulationService {

    private static final Logger log = LoggerFactory.getLogger(SoilMoistureSimulationService.class);

    private final SoilMoistureGenerator generator;
    private final SoilMoistureEventPublisher eventPublisher;
    private final List<Long> parcelIds;

    /** Last event generated for each parcel (parcelId -> event). */
    private final Map<Long, SoilMoistureEventDTO> latestEvents = new ConcurrentHashMap<>();

    private ActiveIrrigations irrigations;

    @Value("${simulation.soil.enabled:true}")
    private boolean simulationEnabled;

    public SoilMoistureSimulationService(SoilMoistureGenerator generator,
                                         SoilMoistureEventPublisher eventPublisher,
                                         @Value("${simulation.soil.parcel-ids:1,2,3}") List<Long> parcelIds) {
        this.generator = generator;
        this.eventPublisher = eventPublisher;
        this.parcelIds = List.copyOf(parcelIds);
    }

    /**
     * Generates one measurement for the given parcel, stores it and publishes it.
     */
    public SoilMoistureEventDTO generateAndPublish(Long parcelId) {
        boolean irrigating = irrigations != null && irrigations.isIrrigating(parcelId);
        SoilMoistureReading reading = generator.generate(parcelId, irrigating);
        SoilMoistureEventDTO event = toEvent(reading);

        // Store first, so the REST API still has data if RabbitMQ is unavailable
        latestEvents.put(parcelId, event);
        eventPublisher.publish(event);
        return event;
    }

    /**
     * Generates and publishes one measurement for every configured parcel.
     * A failure on one parcel does not stop the others.
     */
    public List<SoilMoistureEventDTO> generateAndPublishAll() {
        List<SoilMoistureEventDTO> events = new ArrayList<>();
        for (Long parcelId : parcelIds) {
            try {
                events.add(generateAndPublish(parcelId));
            } catch (Exception e) {
                log.error("Failed to publish soil moisture for parcel {}", parcelId, e);
            }
        }
        return events;
    }

    /**
     * Runs repeatedly while enabled. Interval is configurable in application.yml.
     */
    @Scheduled(fixedDelayString = "${simulation.soil.interval-ms:60000}")
    public void generateOnSchedule() {
        if (simulationEnabled) {
            generateAndPublishAll();
        }
    }

    @Autowired(required = false)
    public void setActiveIrrigations(ActiveIrrigations irrigations) {
        this.irrigations = irrigations;
    }

    public List<SoilMoistureEventDTO> getLatestEvents() {
        return List.copyOf(latestEvents.values());
    }

    public Optional<SoilMoistureEventDTO> getLatestEvent(Long parcelId) {
        return Optional.ofNullable(latestEvents.get(parcelId));
    }

    private SoilMoistureEventDTO toEvent(SoilMoistureReading reading) {
        return new SoilMoistureEventDTO(
                reading.parcelId(),
                reading.moisturePercent(),
                reading.generatedAt()
        );
    }
}
