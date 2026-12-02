
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.aquasol.irrigation.repository.IrrigationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IrrigationServiceTest {

    @Mock
    private IrrigationRepository irrigationRepository;

    @Mock
    private FarmServiceClient farmServiceClient;

    @Mock
    private PumpSimulator pumpSimulator;

    @Mock
    private PumpStatusService pumpStatusService;

    @Mock
    private IrrigationWaterEventPublisher waterEventPublisher;

    private IrrigationService irrigationService;

    @BeforeEach
    void setUp() {
        irrigationService = new IrrigationService(
                irrigationRepository,
                farmServiceClient,
                pumpSimulator,
                pumpStatusService
        );
        irrigationService.setWaterEventPublisher(waterEventPublisher);
    }

    @Test
    void shouldStartIrrigationWhenParcelIsValid() {

        when(irrigationRepository.existsByParcelIdAndStatus(
                2L, IrrigationStatus.RUNNING
        )).thenReturn(false);

        when(irrigationRepository.save(any(Irrigation.class)))
                .thenAnswer(invocation -> {
                    Irrigation irrigation = invocation.getArgument(0);
                    ReflectionTestUtils.setField(irrigation, "id", 1L);
                    return irrigation;
                });

        when(pumpSimulator.startPump(1L)).thenReturn(true);

        Irrigation result = irrigationService.startIrrigation(
                1L, 2L, 10L, "Bearer test-token"
        );

        assertThat(result.getFarmId()).isEqualTo(1L);
        assertThat(result.getParcelId()).isEqualTo(2L);
        assertThat(result.getUserId()).isEqualTo(10L);
        assertThat(result.getStatus()).isEqualTo(IrrigationStatus.RUNNING);

        verify(farmServiceClient).verifyParcelOwnership(
                1L, 2L, "Bearer test-token"
        );
        verify(pumpSimulator).startPump(1L);
        verify(pumpStatusService).confirmRunning(1L, 2L, 10L, 1L);
        verify(irrigationRepository).save(any(Irrigation.class));
    }

    @Test
    void shouldRejectWhenIrrigationAlreadyRunning() {

        when(irrigationRepository.existsByParcelIdAndStatus(
                2L, IrrigationStatus.RUNNING
        )).thenReturn(true);

        assertThatThrownBy(() ->
                irrigationService.startIrrigation(
                        1L, 2L, 10L, "Bearer test-token"
                )
        ).isInstanceOf(ResponseStatusException.class);

        verify(irrigationRepository, never()).save(any(Irrigation.class));
        verifyNoInteractions(pumpSimulator);
    }

    @Test
    void shouldNotStartWhenParcelVerificationFails() {

        doThrow(new ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND,
                "Parcel not found"
        )).when(farmServiceClient).verifyParcelOwnership(
                1L, 2L, "Bearer test-token"
        );

        assertThatThrownBy(() ->
                irrigationService.startIrrigation(
                        1L, 2L, 10L, "Bearer test-token"
                )
        ).isInstanceOf(ResponseStatusException.class);

        verify(irrigationRepository, never()).save(any(Irrigation.class));
        verifyNoInteractions(pumpSimulator);
    }

    @Test
    void shouldNotStartIrrigationWhenPumpCommandFails() {

        when(irrigationRepository.existsByParcelIdAndStatus(
                2L, IrrigationStatus.RUNNING
        )).thenReturn(false);

        when(irrigationRepository.save(any(Irrigation.class)))
                .thenAnswer(invocation -> {
                    Irrigation irrigation = invocation.getArgument(0);
                    ReflectionTestUtils.setField(irrigation, "id", 1L);
                    return irrigation;
                });

        when(pumpSimulator.startPump(1L)).thenReturn(false);

        assertThatThrownBy(() ->
                irrigationService.startIrrigation(
                        1L, 2L, 10L, "Bearer test-token"
                )
        ).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("503");

        verify(pumpStatusService).recordCommandFailure(
                1L, 2L, 10L, "Pump start command failed."
        );
        verify(pumpStatusService, never())
                .confirmRunning(any(), any(), any(), any());
    }

    @Test
    void shouldStopRunningIrrigationWhenPumpConfirms() {

        Irrigation irrigation = createRunningIrrigation();

        when(irrigationRepository.findByIdAndUserId(1L, 10L))
                .thenReturn(Optional.of(irrigation));
        when(pumpSimulator.stopPump(1L)).thenReturn(true);
        when(irrigationRepository.save(irrigation)).thenReturn(irrigation);

        Irrigation result = irrigationService.stopIrrigation(1L, 10L);

        assertThat(result.getStatus()).isEqualTo(IrrigationStatus.STOPPED);
        assertThat(result.getStoppedAt()).isNotNull();

        verify(pumpSimulator).stopPump(1L);
        verify(pumpStatusService).confirmStopped(1L, 2L, 10L);
        verify(irrigationRepository).save(irrigation);
        verify(waterEventPublisher).publishCompleted(irrigation);
    }

    @Test
    void shouldReturnNotFoundWhenIrrigationDoesNotExist() {

        when(irrigationRepository.findByIdAndUserId(99L, 10L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                irrigationService.stopIrrigation(99L, 10L)
        )
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");

        verify(pumpSimulator, never()).stopPump(any());
        verify(irrigationRepository, never()).save(any(Irrigation.class));
        verify(waterEventPublisher, never()).publishCompleted(any());
    }

    @Test
    void shouldRejectWhenIrrigationIsAlreadyStopped() {

        Irrigation irrigation = createRunningIrrigation();
        irrigation.stop();

        when(irrigationRepository.findByIdAndUserId(1L, 10L))
                .thenReturn(Optional.of(irrigation));

        assertThatThrownBy(() ->
                irrigationService.stopIrrigation(1L, 10L)
        )
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409");

        verify(pumpSimulator, never()).stopPump(any());
        verify(irrigationRepository, never()).save(any(Irrigation.class));
    }

    @Test
    void shouldNotUpdateIrrigationWhenPumpStopFails() {

        Irrigation irrigation = createRunningIrrigation();

        when(irrigationRepository.findByIdAndUserId(1L, 10L))
                .thenReturn(Optional.of(irrigation));
        when(pumpSimulator.stopPump(1L)).thenReturn(false);

        assertThatThrownBy(() ->
                irrigationService.stopIrrigation(1L, 10L)
        )
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("503");

        assertThat(irrigation.getStatus()).isEqualTo(IrrigationStatus.RUNNING);
        assertThat(irrigation.getStoppedAt()).isNull();

        verify(pumpStatusService).recordCommandFailure(
                1L, 2L, 10L, "Pump stop command failed."
        );
        verify(pumpStatusService, never()).confirmStopped(any(), any(), any());
        verify(irrigationRepository, never()).save(any(Irrigation.class));
        verify(waterEventPublisher, never()).publishCompleted(any());
    }

    private Irrigation createRunningIrrigation() {
        Irrigation irrigation = new Irrigation(1L, 2L, 10L);
        ReflectionTestUtils.setField(irrigation, "id", 1L);
        return irrigation;
    }
}
