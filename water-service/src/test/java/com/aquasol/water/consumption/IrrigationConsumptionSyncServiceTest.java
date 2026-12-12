package com.aquasol.water.consumption;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.reservoir.WaterReservoir;
import com.aquasol.water.reservoir.WaterReservoirRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IrrigationConsumptionSyncServiceTest {
    @Mock IrrigationWaterConsumptionRepository records;
    @Mock WaterReservoirRepository reservoirs;
    @Mock WaterMeasurementRepository measurements;
    IrrigationConsumptionSyncService service;

    @Test
    void integratesMeasuredFlowOnceAndIgnoresDuplicateDelivery() {
        Instant start = Instant.parse("2026-11-28T10:00:00Z");
        Instant end = start.plusSeconds(1800);
        IrrigationConsumptionEvent event = new IrrigationConsumptionEvent(72L, 4L, start, end);
        WaterReservoir reservoir = new WaterReservoir("tank-4", 1000, 100, start);
        when(records.existsByIrrigationId(72L)).thenReturn(false, true);
        when(reservoirs.findByFarmIdOrderByTankIdAsc(4L)).thenReturn(List.of(reservoir));
        when(measurements.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(eq("tank-4"), eq(start), eq(end), any()))
                .thenReturn(List.of(measurement(start, 20), measurement(end, 40)));
        when(records.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = new IrrigationConsumptionSyncService(records, reservoirs, measurements,
                Clock.fixed(Instant.parse("2026-11-28T11:00:00Z"), ZoneOffset.UTC));

        service.synchronize(event);
        service.synchronize(event);

        ArgumentCaptor<IrrigationWaterConsumption> saved = ArgumentCaptor.forClass(IrrigationWaterConsumption.class);
        verify(records).save(saved.capture());
        assertThat(saved.getValue().getConsumedLiters()).isEqualTo(15.0);
        assertThat(saved.getValue().getSyncStatus()).isEqualTo("SYNCHRONIZED");
        verify(measurements, times(1)).findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(eq("tank-4"), eq(start), eq(end), any());
    }

    @Test
    void recordsMissingSensorWindowForLaterReconciliation() {
        Instant start = Instant.parse("2026-11-28T10:00:00Z");
        IrrigationConsumptionEvent event = new IrrigationConsumptionEvent(73L, 4L, start, start.plusSeconds(30));
        when(records.existsByIrrigationId(73L)).thenReturn(false);
        when(reservoirs.findByFarmIdOrderByTankIdAsc(4L)).thenReturn(List.of(new WaterReservoir("tank-4", 1000, 100, start)));
        when(measurements.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(eq("tank-4"), eq(start), eq(start.plusSeconds(30)), any()))
                .thenReturn(List.of());
        service = new IrrigationConsumptionSyncService(records, reservoirs, measurements, Clock.systemUTC());

        service.synchronize(event);

        ArgumentCaptor<IrrigationWaterConsumption> saved = ArgumentCaptor.forClass(IrrigationWaterConsumption.class);
        verify(records).save(saved.capture());
        assertThat(saved.getValue().getConsumedLiters()).isNull();
        assertThat(saved.getValue().getSyncStatus()).isEqualTo("NO_SENSOR_WINDOW");
    }

    private static WaterMeasurement measurement(Instant time, double flow) {
        return new WaterMeasurement("tank-4", time, 1000, 500, 50, 400, flow);
    }
}
