

package com.aquasol.irrigation.service;

import com.aquasol.irrigation.dto.ScheduleIrrigationRequestDTO;
import com.aquasol.irrigation.entity.IrrigationSchedule;
import com.aquasol.irrigation.enums.IrrigationScheduleStatus;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.aquasol.irrigation.repository.IrrigationRepository;
import com.aquasol.irrigation.repository.IrrigationScheduleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IrrigationScheduleServiceTest {

    @Mock
    private IrrigationScheduleRepository scheduleRepository;

    @Mock
    private IrrigationRepository irrigationRepository;

    @Mock
    private FarmServiceClient farmServiceClient;

    private IrrigationScheduleService scheduleService;

    private final Instant now =
            Instant.parse("2030-01-01T10:00:00Z");

    private final Long userId = 2L;
    private final String authorization = "Bearer test-token";

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);

        scheduleService = new IrrigationScheduleService(
                scheduleRepository,
                irrigationRepository,
                farmServiceClient,
                clock
        );
    }

    @Test
    void shouldCreateValidSchedule() {

        ScheduleIrrigationRequestDTO request =
                new ScheduleIrrigationRequestDTO(
                        1L, 10L, now.plusSeconds(3600), 30
                );

        when(irrigationRepository.existsByParcelIdAndStatus(
                10L, IrrigationStatus.RUNNING
        )).thenReturn(false);

        when(scheduleRepository.findByParcelIdAndStatusIn(
                eq(10L), anyCollection()
        )).thenReturn(List.of());

        when(scheduleRepository.save(any(IrrigationSchedule.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        IrrigationSchedule result = scheduleService.createSchedule(
                request, userId, authorization
        );

        assertNotNull(result);
        assertEquals(10L, result.getParcelId());
        assertEquals(userId, result.getUserId());
        assertEquals(IrrigationScheduleStatus.SCHEDULED, result.getStatus());

        verify(farmServiceClient).verifyParcelOwnership(
                1L, 10L, authorization
        );
    }

    @Test
    void shouldRejectPastDate() {

        ScheduleIrrigationRequestDTO request =
                new ScheduleIrrigationRequestDTO(
                        1L, 10L, now.minusSeconds(60), 30
                );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> scheduleService.createSchedule(
                        request, userId, authorization
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(farmServiceClient);
    }

    @Test
    void shouldRejectScheduleWhenIrrigationIsAlreadyRunning() {

        ScheduleIrrigationRequestDTO request =
                new ScheduleIrrigationRequestDTO(
                        1L, 10L, now.plusSeconds(3600), 30
                );

        when(irrigationRepository.existsByParcelIdAndStatus(
                10L, IrrigationStatus.RUNNING
        )).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> scheduleService.createSchedule(
                        request, userId, authorization
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verifyNoInteractions(scheduleRepository);
    }

    @Test
    void shouldRejectOverlappingSchedule() {

        ScheduleIrrigationRequestDTO request =
                new ScheduleIrrigationRequestDTO(
                        1L, 10L, now.plusSeconds(3600), 30
                );

        IrrigationSchedule existing = new IrrigationSchedule(
                1L, 10L, userId, now.plusSeconds(1800), 60
        );

        when(irrigationRepository.existsByParcelIdAndStatus(
                10L, IrrigationStatus.RUNNING
        )).thenReturn(false);

        when(scheduleRepository.findByParcelIdAndStatusIn(
                eq(10L), anyCollection()
        )).thenReturn(List.of(existing));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> scheduleService.createSchedule(
                        request, userId, authorization
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void shouldRetrieveScheduleOwnedByUser() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, userId, now.plusSeconds(3600), 30
        );

        when(scheduleRepository.findByIdAndUserId(1L, userId))
                .thenReturn(Optional.of(schedule));

        IrrigationSchedule result =
                scheduleService.getSchedule(1L, userId);

        assertEquals(10L, result.getParcelId());
    }

    @Test
    void shouldReturnNotFoundForUnknownSchedule() {

        when(scheduleRepository.findByIdAndUserId(99L, userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> scheduleService.getSchedule(99L, userId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void shouldCancelScheduleOwnedByUser() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, userId, now.plusSeconds(3600), 30
        );

        ReflectionTestUtils.setField(schedule, "id", 7L);

        when(scheduleRepository.findByIdAndUserId(7L, userId))
                .thenReturn(Optional.of(schedule));

        when(scheduleRepository.save(schedule))
                .thenReturn(schedule);

        IrrigationSchedule result =
                scheduleService.cancelSchedule(7L, userId);

        assertEquals(
                IrrigationScheduleStatus.CANCELLED,
                result.getStatus()
        );

        verify(scheduleRepository).save(schedule);
    }

    @Test
    void shouldNotCancelRunningSchedule() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, userId, now.plusSeconds(3600), 30
        );

        schedule.markAsRunning(50L, now);

        when(scheduleRepository.findByIdAndUserId(7L, userId))
                .thenReturn(Optional.of(schedule));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> scheduleService.cancelSchedule(7L, userId)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(scheduleRepository, never()).save(any());
    }

    @Test
    void shouldNotCancelScheduleOwnedByAnotherUser() {

        when(scheduleRepository.findByIdAndUserId(7L, userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> scheduleService.cancelSchedule(7L, userId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }
}