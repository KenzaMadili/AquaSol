package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.repository.IrrigationRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PumpSimulatorTest {

    private final IrrigationWaterEventPublisher events = mock(IrrigationWaterEventPublisher.class);
    private final IrrigationRepository irrigations = mock(IrrigationRepository.class);

    private PumpSimulator pump(boolean startSuccess, boolean stopSuccess) {
        PumpSimulator pump = new PumpSimulator(startSuccess, stopSuccess);
        pump.setEvents(events);
        pump.setIrrigations(irrigations);
        return pump;
    }

    @Test
    void successfulStartTellsTheSimulatorWhichParcelIsIrrigated() {
        Irrigation irrigation = mock(Irrigation.class);
        when(irrigations.findById(5L)).thenReturn(Optional.of(irrigation));

        assertThat(pump(true, true).startPump(5L)).isTrue();

        verify(events).publishPumpStarted(irrigation, 10.0);
    }

    @Test
    void failedStartPublishesNothing() {
        assertThat(pump(false, true).startPump(5L)).isFalse();

        verify(events, never()).publishPumpStarted(any(), anyDouble());
    }

    @Test
    void successfulStopTellsTheSimulator() {
        assertThat(pump(true, true).stopPump(5L)).isTrue();

        verify(events).publishPumpStopped(5L);
    }

    @Test
    void failedStopPublishesNothing() {
        assertThat(pump(true, false).stopPump(5L)).isFalse();

        verify(events, never()).publishPumpStopped(anyLong());
    }

    @Test
    void worksWithoutRabbitMqWiring() {
        PumpSimulator pump = new PumpSimulator(true, true);

        assertThat(pump.startPump(5L)).isTrue();
        assertThat(pump.stopPump(5L)).isTrue();
    }
}
