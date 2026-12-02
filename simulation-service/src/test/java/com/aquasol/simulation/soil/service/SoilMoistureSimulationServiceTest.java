package com.aquasol.simulation.soil.service;

import com.aquasol.simulation.irrigation.ActiveIrrigations;
import com.aquasol.simulation.irrigation.IrrigationCommand;
import com.aquasol.simulation.soil.dto.SoilMoistureEventDTO;
import com.aquasol.simulation.soil.generator.SoilMoistureGenerator;
import com.aquasol.simulation.soil.messaging.SoilMoistureEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class SoilMoistureSimulationServiceTest {

    private SoilMoistureEventPublisher publisher;
    private SoilMoistureSimulationService service;

    @BeforeEach
    void setUp() {
        publisher = mock(SoilMoistureEventPublisher.class);
        service = new SoilMoistureSimulationService(
                new SoilMoistureGenerator(Clock.systemUTC(), new Random(42)),
                publisher, List.of(1L, 2L, 3L));
    }

    @Test
    void publishesOneEventPerConfiguredParcel() {
        List<SoilMoistureEventDTO> events = service.generateAndPublishAll();

        assertThat(events).extracting(SoilMoistureEventDTO::parcelId)
                .containsExactlyInAnyOrder(1L, 2L, 3L);
        verify(publisher, times(3)).publish(any(SoilMoistureEventDTO.class));
    }

    @Test
    void latestEventIsAvailableAfterGeneration() {
        SoilMoistureEventDTO event = service.generateAndPublish(2L);

        assertThat(service.getLatestEvent(2L)).contains(event);
    }

    @Test
    void latestEventIsReplacedByNewerOne() {
        service.generateAndPublish(1L);
        SoilMoistureEventDTO newer = service.generateAndPublish(1L);

        assertThat(service.getLatestEvent(1L)).contains(newer);
        assertThat(service.getLatestEvents()).hasSize(1);
    }

    @Test
    void unknownParcelHasNoLatestEvent() {
        assertThat(service.getLatestEvent(99L)).isEmpty();
    }

    @Test
    void publishFailureDoesNotStopOtherParcelsAndKeepsData() {
        doThrow(new RuntimeException("RabbitMQ unavailable"))
                .when(publisher).publish(any(SoilMoistureEventDTO.class));

        service.generateAndPublishAll();

        // Every parcel was attempted, and data is still available through REST
        verify(publisher, times(3)).publish(any(SoilMoistureEventDTO.class));
        assertThat(service.getLatestEvents()).hasSize(3);
    }

    @Test
    void unknownRealParcelStartsBeingSimulatedWhenRequested() {
        SoilMoistureEventDTO first = service.getOrStartTracking(42L);

        assertThat(first.parcelId()).isEqualTo(42L);
        assertThat(service.trackedParcels()).contains(42L);
        assertThat(service.getOrStartTracking(42L)).isEqualTo(first); // pas de nouvelle mesure a chaque appel
        assertThat(service.generateAndPublishAll()).extracting(SoilMoistureEventDTO::parcelId).contains(42L);
    }

    @Test
    void irrigatedParcelIsTrackedAndItsMoistureRises() {
        // Horloge qui avance de 5 minutes a chaque lecture : l'humidite depend du temps ecoule.
        Clock ticking = new Clock() {
            private Instant now = Instant.parse("2026-12-02T10:00:00Z");
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { now = now.plusSeconds(300); return now; }
        };
        service = new SoilMoistureSimulationService(new SoilMoistureGenerator(ticking, new Random(42)),
                publisher, List.of(1L, 2L, 3L));
        ActiveIrrigations irrigations = new ActiveIrrigations();
        service.setActiveIrrigations(irrigations);
        double before = service.getOrStartTracking(7L).moisturePercent();

        irrigations.start(new IrrigationCommand(1L, 1L, 7L, 10.0));
        service.generateAndPublishAll();
        double after = service.generateAndPublishAll().stream()
                .filter(event -> event.parcelId().equals(7L)).findFirst().orElseThrow().moisturePercent();

        assertThat(after).isGreaterThan(before);
    }
}
