
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.dto.PumpStatusResponseDTO;
import com.aquasol.irrigation.entity.Pump;
import com.aquasol.irrigation.enums.PumpStatus;
import com.aquasol.irrigation.repository.PumpRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PumpStatusServiceTest {

    @Mock
    private PumpRepository pumpRepository;

    private PumpStatusService pumpStatusService;

    private final Instant fixedNow =
            Instant.parse("2026-11-19T14:00:00Z");

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(fixedNow, ZoneOffset.UTC);

        pumpStatusService = new PumpStatusService(
                pumpRepository,
                clock,
                300
        );
    }

    @Test
    void shouldReturnUnknownStatusWhenPumpHasNeverBeenUpdated() {
        Pump pump = mock(Pump.class);

        when(pump.getId()).thenReturn(1L);
        when(pump.getStatus()).thenReturn(PumpStatus.UNKNOWN);
        when(pump.getLastUpdatedAt()).thenReturn(null);
        when(pump.getParcelId()).thenReturn(10L);
        when(pump.getActiveIrrigationId()).thenReturn(null);
        when(pump.getLastCommandMessage()).thenReturn(null);

        when(pumpRepository.findByIdAndUserId(1L, 2L))
                .thenReturn(Optional.of(pump));

        PumpStatusResponseDTO response =
                pumpStatusService.getPumpStatus(1L, 2L);

        assertEquals(1L, response.pumpId());
        assertEquals(PumpStatus.UNKNOWN, response.status());
        assertNull(response.lastUpdatedAt());
        assertEquals(10L, response.associatedParcelId());
        assertNull(response.activeIrrigationId());
        assertTrue(response.stale());
    }

    @Test
    void shouldReturnRunningStatusWithActiveIrrigation() {
        Pump pump = mock(Pump.class);

        when(pump.getId()).thenReturn(1L);
        when(pump.getStatus()).thenReturn(PumpStatus.RUNNING);
        when(pump.getLastUpdatedAt()).thenReturn(fixedNow.minusSeconds(30));
        when(pump.getParcelId()).thenReturn(10L);
        when(pump.getActiveIrrigationId()).thenReturn(50L);
        when(pump.getLastCommandMessage()).thenReturn(null);

        when(pumpRepository.findByIdAndUserId(1L, 2L))
                .thenReturn(Optional.of(pump));

        PumpStatusResponseDTO response =
                pumpStatusService.getPumpStatus(1L, 2L);

        assertEquals(PumpStatus.RUNNING, response.status());
        assertEquals(50L, response.activeIrrigationId());
        assertEquals(fixedNow.minusSeconds(30), response.lastUpdatedAt());
        assertFalse(response.stale());
    }

    @Test
    void shouldReturnStoppedStatusWithoutActiveIrrigation() {
        Pump pump = mock(Pump.class);

        when(pump.getId()).thenReturn(1L);
        when(pump.getStatus()).thenReturn(PumpStatus.STOPPED);
        when(pump.getLastUpdatedAt()).thenReturn(fixedNow.minusSeconds(20));
        when(pump.getParcelId()).thenReturn(10L);
        when(pump.getActiveIrrigationId()).thenReturn(null);
        when(pump.getLastCommandMessage()).thenReturn(null);

        when(pumpRepository.findByIdAndUserId(1L, 2L))
                .thenReturn(Optional.of(pump));

        PumpStatusResponseDTO response =
                pumpStatusService.getPumpStatus(1L, 2L);

        assertEquals(PumpStatus.STOPPED, response.status());
        assertNull(response.activeIrrigationId());
        assertFalse(response.stale());
    }

    @Test
    void shouldMarkPumpStatusAsStaleWhenLastUpdateIsTooOld() {
        Pump pump = mock(Pump.class);

        when(pump.getId()).thenReturn(1L);
        when(pump.getStatus()).thenReturn(PumpStatus.RUNNING);
        when(pump.getLastUpdatedAt()).thenReturn(fixedNow.minusSeconds(600));
        when(pump.getParcelId()).thenReturn(10L);
        when(pump.getActiveIrrigationId()).thenReturn(50L);
        when(pump.getLastCommandMessage()).thenReturn(null);

        when(pumpRepository.findByIdAndUserId(1L, 2L))
                .thenReturn(Optional.of(pump));

        PumpStatusResponseDTO response =
                pumpStatusService.getPumpStatus(1L, 2L);

        assertEquals(PumpStatus.RUNNING, response.status());
        assertTrue(response.stale());
    }

    @Test
    void shouldReturnNotFoundWhenPumpDoesNotBelongToUser() {
        when(pumpRepository.findByIdAndUserId(1L, 999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> pumpStatusService.getPumpStatus(1L, 999L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void shouldReturnAllPumpsForFarmAndUser() {
        Pump firstPump = mock(Pump.class);
        Pump secondPump = mock(Pump.class);

        when(firstPump.getId()).thenReturn(1L);
        when(firstPump.getStatus()).thenReturn(PumpStatus.RUNNING);
        when(firstPump.getLastUpdatedAt()).thenReturn(fixedNow);
        when(firstPump.getParcelId()).thenReturn(10L);
        when(firstPump.getActiveIrrigationId()).thenReturn(50L);
        when(firstPump.getLastCommandMessage()).thenReturn(null);

        when(secondPump.getId()).thenReturn(2L);
        when(secondPump.getStatus()).thenReturn(PumpStatus.STOPPED);
        when(secondPump.getLastUpdatedAt()).thenReturn(fixedNow);
        when(secondPump.getParcelId()).thenReturn(20L);
        when(secondPump.getActiveIrrigationId()).thenReturn(null);
        when(secondPump.getLastCommandMessage()).thenReturn(null);

        when(pumpRepository.findByFarmIdAndUserIdOrderByIdAsc(5L, 2L))
                .thenReturn(List.of(firstPump, secondPump));

        List<PumpStatusResponseDTO> responses =
                pumpStatusService.getPumpsByFarm(5L, 2L);

        assertEquals(2, responses.size());
        assertEquals(PumpStatus.RUNNING, responses.get(0).status());
        assertEquals(PumpStatus.STOPPED, responses.get(1).status());
        assertFalse(responses.get(0).stale());
        assertFalse(responses.get(1).stale());
    }

    @Test
    void shouldReturnEmptyListWhenFarmHasNoRegisteredPumps() {
        when(pumpRepository.findByFarmIdAndUserIdOrderByIdAsc(5L, 2L))
                .thenReturn(List.of());

        List<PumpStatusResponseDTO> responses =
                pumpStatusService.getPumpsByFarm(5L, 2L);

        assertNotNull(responses);
        assertTrue(responses.isEmpty());
    }

    @Test
    void knownPumpErrorAndRunningStatesCannotStartAnotherIrrigation() {
        Pump pump = mock(Pump.class);
        when(pump.getFarmId()).thenReturn(1L);
        when(pump.getUserId()).thenReturn(2L);
        when(pump.getStatus()).thenReturn(PumpStatus.ERROR);
        when(pumpRepository.findByParcelId(10L)).thenReturn(Optional.of(pump));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> pumpStatusService.verifyStartAvailable(1L, 10L, 2L));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());

        when(pump.getStatus()).thenReturn(PumpStatus.RUNNING);
        ResponseStatusException running = assertThrows(ResponseStatusException.class,
                () -> pumpStatusService.verifyStartAvailable(1L, 10L, 2L));
        assertEquals(HttpStatus.CONFLICT, running.getStatusCode());
    }

    @Test
    void unknownPumpStateIsAllowedForTheExistingPumpSimulator() {
        when(pumpRepository.findByParcelId(10L)).thenReturn(Optional.empty());
        assertDoesNotThrow(() -> pumpStatusService.verifyStartAvailable(1L, 10L, 2L));
    }
}
