package com.aquasol.solar.measurement;

import com.aquasol.solar.installation.SolarInstallation;
import com.aquasol.solar.installation.SolarInstallationNotFoundException;
import com.aquasol.solar.installation.SolarInstallationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import com.aquasol.solar.farm.FarmDirectory;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import({SolarMeasurementService.class, SolarMeasurementServiceTest.FarmConfig.class})
class SolarMeasurementServiceTest {
    @Autowired SolarMeasurementService service;
    @Autowired SolarInstallationRepository installations;
    @Autowired SolarMeasurementRepository measurements;
    private final Instant first = Instant.parse("2026-11-20T10:00:00Z");
    private final Instant second = Instant.parse("2026-11-20T10:15:00Z");
    private static final String AUTHORIZATION = "Bearer test-token";

    @TestConfiguration
    static class FarmConfig {
        @Bean FarmDirectory farmDirectory() { return authorization -> java.util.List.of(1L); }
    }

    @BeforeEach
    void seed() {
        var installation = installations.save(new SolarInstallation("solar-system-1", first, 1L));
        measurements.save(new SolarMeasurement("power-1", installation, 2000, MeasurementType.POWER, "W", first, "event-1"));
        measurements.save(new SolarMeasurement("energy-1", installation, 500, MeasurementType.ENERGY, "Wh", first, "event-1"));
        measurements.save(new SolarMeasurement("power-2", installation, 3000, MeasurementType.POWER, "W", second, "event-2"));
        measurements.save(new SolarMeasurement("energy-2", installation, 750, MeasurementType.ENERGY, "Wh", second, "event-2"));
    }

    @Test
    void productionKeepsPowerAndEnergyUnitsSeparate() {
        var response = service.production(AUTHORIZATION, "solar-system-1");
        assertEquals(3000.0, response.currentPower());
        assertEquals(750.0, response.energyProduced());
        assertEquals("W", response.powerUnit());
        assertEquals("Wh", response.energyUnit());
    }

    @Test
    void availabilityReportsProducedEnergyWithoutInventingNetAvailability() {
        var response = service.availability(AUTHORIZATION, "solar-system-1", first, second);
        assertEquals(1250.0, response.producedEnergy());
        assertNull(response.consumedEnergy());
        assertNull(response.storedEnergy());
        assertNull(response.availableEnergy());
        assertEquals("NET_UNAVAILABLE_NO_CONSUMPTION_OR_STORAGE_DATA", response.calculationStatus());
    }

    @Test
    void historyFiltersChronologicallyAndPaginates() {
        var response = service.history(AUTHORIZATION, "solar-system-1", first, second, 0, 2, "measuredAt,asc", null);
        assertEquals(4, response.totalElements());
        assertEquals(2, response.measurements().size());
        assertEquals(first, response.measurements().get(0).measuredAt());
        assertEquals(2, response.totalPages());
    }

    @Test
    void rejectsInvalidPeriodAndUnknownInstallation() {
        assertThrows(IllegalArgumentException.class, () -> service.history(AUTHORIZATION, "solar-system-1", second, first, 0, 10, null, null));
        assertThrows(SolarInstallationNotFoundException.class, () -> service.production(AUTHORIZATION, "missing"));
    }
}
