package com.aquasol.solar.ingest;

import com.aquasol.solar.installation.SolarInstallationRepository;
import com.aquasol.solar.measurement.MeasurementType;
import com.aquasol.solar.measurement.SolarMeasurementRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.amqp.core.Message;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import(SolarIngestService.class)
class SolarIngestServiceTest {
    @Autowired SolarIngestService ingestService;
    @Autowired SolarInstallationRepository installations;
    @Autowired SolarMeasurementRepository measurements;

    @Test
    void persistsPowerAndIntervalEnergyAndMakesRepeatedEventIdempotent() {
        var event = new SolarSimulatorEvent("solar-system-1", 1L, 2500.0, 625.0,
                Instant.parse("2026-11-20T12:00:00Z"));

        ingestService.ingest(event);
        ingestService.ingest(event);

        assertEquals(1, installations.count());
        assertEquals(2, measurements.count());
        var power = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                "solar-system-1", MeasurementType.POWER).orElseThrow();
        var energy = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                "solar-system-1", MeasurementType.ENERGY).orElseThrow();
        assertEquals(2500.0, power.getValue());
        assertEquals("W", power.getUnit());
        assertEquals(625.0, energy.getValue());
        assertEquals("Wh", energy.getUnit());
    }

    @Test
    void rejectsNegativeOrNonFiniteMeasurements() {
        assertThrows(InvalidSolarEventException.class, () -> ingestService.ingest(
                new SolarSimulatorEvent("solar-system-1", 1L, -1.0, 0.0, Instant.now())));
        assertEquals(0, measurements.count());
    }

    @Test
    void rejectsReadingsDatedInTheFuture() {
        ingestService.setClock(java.time.Clock.fixed(Instant.parse("2026-12-02T08:00:00Z"), java.time.ZoneOffset.UTC));
        try {
            assertThrows(InvalidSolarEventException.class, () -> ingestService.ingest(
                    new SolarSimulatorEvent("solar-system-1", 1L, 2500.0, 625.0, Instant.parse("2026-12-10T08:35:00Z"))));
            assertEquals(0, measurements.count());

            // One minute ahead stays accepted (small clock difference between containers)
            ingestService.ingest(new SolarSimulatorEvent("solar-system-1", 1L, 2500.0, 625.0,
                    Instant.parse("2026-12-02T08:01:00Z")));
            assertEquals(2, measurements.count());
        } finally {
            ingestService.setClock(java.time.Clock.systemUTC());
        }
    }

    @Test
    void consumesTheSimulatorRabbitPayloadAndPersistsItsReadings() {
        var listener = new SolarMeasurementListener(JsonMapper.builder().findAndAddModules().build(), ingestService);
        byte[] payload = "{\"systemId\":\"solar-system-1\",\"farmId\":1,\"powerWatts\":1800.0,\"availableEnergyWh\":450.0,\"timestamp\":\"2026-11-20T12:15:00Z\"}"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);

        listener.onMessage(new Message(payload));

        assertEquals(2, measurements.count());
        assertEquals(1, installations.count());
    }
}
