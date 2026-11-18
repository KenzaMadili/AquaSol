package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.aquasol.irrigation.repository.IrrigationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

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

    private IrrigationService irrigationService;

    @BeforeEach
    void setUp() {
        irrigationService = new IrrigationService(
                irrigationRepository,
                farmServiceClient
        );
    }

    @Test
    void shouldStartIrrigationWhenParcelIsValid() {

        when(irrigationRepository.existsByParcelIdAndStatus(
                2L, IrrigationStatus.RUNNING
        )).thenReturn(false);

        when(irrigationRepository.save(any(Irrigation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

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
    }
}