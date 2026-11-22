
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IrrigationScheduleExecutionServiceTest {

    @Mock
    private IrrigationScheduleRepository scheduleRepository;

    @Mock
    private IrrigationRepository irrigationRepository;

    @Mock
    private PumpSimulator pumpSimulator;

    @Mock
    private PumpStatusService pumpStatusService;

    private IrrigationScheduleExecutionService executionService;

    private final Instant now =
            Instant.parse("2030-01-01T12:00:00Z");

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);

        executionService = new IrrigationScheduleExecutionService(
                scheduleRepository,
                irrigationRepository,
                pumpSimulator,
                pumpStatusService,
                clock
        );
    }

    @Test
    void shouldStartDueSchedule() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, 2L, now.minusSeconds(60), 30
        );

        ReflectionTestUtils.setField(schedule, "id", 1L);

        when(scheduleRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(schedule));

        when(irrigationRepository.existsByParcelIdAndStatus(
                10L, IrrigationStatus.RUNNING
        )).thenReturn(false);

        when(irrigationRepository.save(any(Irrigation.class)))
                .thenAnswer(invocation -> {
                    Irrigation irrigation = invocation.getArgument(0);
                    ReflectionTestUtils.setField(irrigation, "id", 50L);
                    return irrigation;
                });

        when(pumpSimulator.startPump(50L)).thenReturn(true);

        executionService.executeSchedule(1L);

        assertEquals(
                IrrigationScheduleStatus.RUNNING,
                schedule.getStatus()
        );

        assertEquals(50L, schedule.getIrrigationId());

        verify(pumpSimulator).startPump(50L);
        verify(pumpStatusService).confirmRunning(1L, 10L, 2L, 50L);
    }

    @Test
    void shouldNotExecuteScheduleTwice() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, 2L, now.minusSeconds(60), 30
        );

        ReflectionTestUtils.setField(schedule, "id", 1L);
        schedule.markAsRunning(50L, now.minusSeconds(60));

        when(scheduleRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(schedule));

        executionService.executeSchedule(1L);

        verifyNoInteractions(pumpSimulator);
        verify(irrigationRepository, never()).save(any());
    }

    @Test
    void shouldNotStartScheduleBeforeScheduledTime() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, 2L, now.plusSeconds(600), 30
        );

        ReflectionTestUtils.setField(schedule, "id", 1L);

        when(scheduleRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(schedule));

        executionService.executeSchedule(1L);

        assertEquals(
                IrrigationScheduleStatus.SCHEDULED,
                schedule.getStatus()
        );

        verifyNoInteractions(pumpSimulator);
    }

    @Test
    void shouldCompleteIrrigationAfterDuration() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, 2L, now.minusSeconds(600), 5
        );

        ReflectionTestUtils.setField(schedule, "id", 1L);
        schedule.markAsRunning(50L, now.minusSeconds(600));

        Irrigation irrigation = new Irrigation(1L, 10L, 2L);
        ReflectionTestUtils.setField(irrigation, "id", 50L);

        when(scheduleRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(schedule));

        when(pumpSimulator.stopPump(50L)).thenReturn(true);

        when(irrigationRepository.findById(50L))
                .thenReturn(Optional.of(irrigation));

        executionService.completeSchedule(1L);

        assertEquals(
                IrrigationScheduleStatus.COMPLETED,
                schedule.getStatus()
        );

        assertEquals(
                IrrigationStatus.COMPLETED,
                irrigation.getStatus()
        );

        verify(pumpSimulator).stopPump(50L);
        verify(pumpStatusService).confirmStopped(1L, 10L, 2L);
        verify(irrigationRepository).save(irrigation);
    }

    @Test
    void shouldNotCompleteWhenPumpStopFails() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, 2L, now.minusSeconds(600), 5
        );

        ReflectionTestUtils.setField(schedule, "id", 1L);
        schedule.markAsRunning(50L, now.minusSeconds(600));

        when(scheduleRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(schedule));

        Irrigation irrigation = new Irrigation(1L, 10L, 2L);
        ReflectionTestUtils.setField(irrigation, "id", 50L);

        when(irrigationRepository.findById(50L))
                .thenReturn(Optional.of(irrigation));

        when(pumpSimulator.stopPump(50L)).thenReturn(false);

        executionService.completeSchedule(1L);

        assertEquals(
                IrrigationScheduleStatus.RUNNING,
                schedule.getStatus()
        );

        verify(pumpStatusService).recordCommandFailure(
                1L, 10L, 2L, "Scheduled pump stop command failed."
        );

        verify(pumpStatusService, never())
                .confirmStopped(any(), any(), any());

        verify(irrigationRepository, never()).save(any());
    }

    @Test
    void shouldMarkScheduleAsFailedWhenPumpStartFails() {

        IrrigationSchedule schedule = new IrrigationSchedule(
                1L, 10L, 2L, now.minusSeconds(60), 30
        );

        ReflectionTestUtils.setField(schedule, "id", 1L);

        when(scheduleRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(schedule));

        when(irrigationRepository.existsByParcelIdAndStatus(
                10L, IrrigationStatus.RUNNING
        )).thenReturn(false);

        when(irrigationRepository.save(any(Irrigation.class)))
                .thenAnswer(invocation -> {
                    Irrigation irrigation = invocation.getArgument(0);
                    ReflectionTestUtils.setField(irrigation, "id", 50L);
                    return irrigation;
                });

        when(pumpSimulator.startPump(50L)).thenReturn(false);

        executionService.executeSchedule(1L);

        assertEquals(
                IrrigationScheduleStatus.FAILED,
                schedule.getStatus()
        );

        verify(pumpSimulator).startPump(50L);
        verify(irrigationRepository).delete(any(Irrigation.class));

        verify(pumpStatusService).recordCommandFailure(
                1L, 10L, 2L, "Scheduled pump start command failed."
        );

        verify(pumpStatusService, never())
                .confirmRunning(any(), any(), any(), any());
    }
}