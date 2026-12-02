package com.aquasol.water.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.aquasol.water.farm.FarmServiceClient;
import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.reservoir.WaterReservoir;
import com.aquasol.water.reservoir.WaterReservoirRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Seuls les depots (des interfaces) sont simules. Les entites sont de vrais objets, et le Farm Service
 * est remplace par un faux client qui note les fermes verifiees et refuse celles des autres agriculteurs.
 */
class TankAccessGuardTest {

    private static final String TOKEN = "Bearer farmer";
    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    /** Faux Farm Service : la ferme 4 n'appartient pas a l'utilisateur. */
    private static final class FakeFarmService extends FarmServiceClient {
        final List<Long> checked = new ArrayList<>();

        FakeFarmService() {
            super("http://farm-service.invalid");
        }

        @Override
        public void verifyFarmAccess(Long farmId, String authorization) {
            checked.add(farmId);
            if (farmId == 4L) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ferme introuvable.");
            }
        }
    }

    private final WaterReservoirRepository reservoirs = mock(WaterReservoirRepository.class);
    private final WaterMeasurementRepository measurements = mock(WaterMeasurementRepository.class);
    private final FakeFarmService farms = new FakeFarmService();
    private final TankAccessGuard guard = new TankAccessGuard(reservoirs, measurements, farms);

    private static WaterReservoir reservoir(String tankId, Long farmId) {
        WaterReservoir reservoir = new WaterReservoir(tankId, 10_000, 1_000, NOW);
        if (farmId != null) {
            reservoir.associateWith(farmId, NOW);
        }
        return reservoir;
    }

    @Test
    void ownerOfTheFarmCanReadItsTank() {
        when(reservoirs.findByTankId("tank-1")).thenReturn(Optional.of(reservoir("tank-1", 2L)));

        assertEquals("tank-1", guard.verify("tank-1", TOKEN));
        assertEquals(List.of(2L), farms.checked);
    }

    @Test
    void anotherFarmersTankIsRefused() {
        when(reservoirs.findByTankId("tank-1")).thenReturn(Optional.of(reservoir("tank-1", 4L)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> guard.verify("tank-1", TOKEN));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void withoutTankIdTheLatestMeasuredTankIsChecked() {
        WaterMeasurement latest = new WaterMeasurement("tank-9", NOW, 10_000, 5_000, 50, 4_000, 100);
        when(measurements.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.of(latest));
        when(reservoirs.findByTankId("tank-9")).thenReturn(Optional.of(reservoir("tank-9", 2L)));

        assertEquals("tank-9", guard.verify(null, TOKEN));
        assertEquals(List.of(2L), farms.checked);
    }

    @Test
    void unassociatedTankStaysReadableSoItCanBeClaimed() {
        when(reservoirs.findByTankId("tank-1")).thenReturn(Optional.of(reservoir("tank-1", null)));

        assertEquals("tank-1", guard.verify("tank-1", TOKEN));
        assertTrue(farms.checked.isEmpty());
    }

    @Test
    void noMeasurementYetReturnsNull() {
        when(measurements.findFirstByOrderByRecordedAtDesc()).thenReturn(Optional.empty());

        assertNull(guard.verify(" ", TOKEN));
    }
}
