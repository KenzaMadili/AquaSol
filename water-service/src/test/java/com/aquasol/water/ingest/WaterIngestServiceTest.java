package com.aquasol.water.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.reservoir.WaterReservoirRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WaterIngestServiceTest {

    private static final Instant T = Instant.parse("2026-11-12T08:00:00Z");

    @Mock
    private WaterMeasurementRepository repository;
    @Mock
    private WaterReservoirRepository reservoirs;
    @InjectMocks
    private WaterIngestService service;

    private static WaterMessage valid() {
        return new WaterMessage("tank-1", T, 1000.0, 500.0, 50.0, 400.0, 30.0);
    }

    @Test
    void savesValidMeasurement() {
        when(repository.existsByTankIdAndRecordedAt("tank-1", T)).thenReturn(false);
        when(reservoirs.findByTankId("tank-1")).thenReturn(java.util.Optional.empty());

        assertThat(service.ingest(valid())).isTrue();

        ArgumentCaptor<WaterMeasurement> captor = ArgumentCaptor.forClass(WaterMeasurement.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getLevelLiters()).isEqualTo(500.0);
        assertThat(captor.getValue().getRecordedAt()).isEqualTo(T);
    }

    @Test
    void ignoresDuplicateMessage() {
        when(repository.existsByTankIdAndRecordedAt("tank-1", T)).thenReturn(true);

        assertThat(service.ingest(valid())).isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsMissingTankId() {
        WaterMessage m = new WaterMessage(" ", T, 1000.0, 500.0, 50.0, 400.0, 30.0);
        assertThatThrownBy(() -> service.ingest(m)).isInstanceOf(InvalidWaterMessageException.class);
    }

    @Test
    void rejectsMissingTimestampOrNumbers() {
        assertThatThrownBy(() -> service.ingest(new WaterMessage("t", null, 1000.0, 500.0, 50.0, 400.0, 30.0)))
                .isInstanceOf(InvalidWaterMessageException.class);
        assertThatThrownBy(() -> service.ingest(new WaterMessage("t", T, 1000.0, null, 50.0, 400.0, 30.0)))
                .isInstanceOf(InvalidWaterMessageException.class);
    }

    @Test
    void rejectsLevelAboveCapacity() {
        assertThatThrownBy(() -> service.ingest(new WaterMessage("t", T, 1000.0, 1200.0, 50.0, 400.0, 30.0)))
                .isInstanceOf(InvalidWaterMessageException.class);
    }

    @Test
    void rejectsAvailableAboveLevelAndNegativeConsumption() {
        assertThatThrownBy(() -> service.ingest(new WaterMessage("t", T, 1000.0, 500.0, 50.0, 600.0, 30.0)))
                .isInstanceOf(InvalidWaterMessageException.class);
        assertThatThrownBy(() -> service.ingest(new WaterMessage("t", T, 1000.0, 500.0, 50.0, 400.0, -1.0)))
                .isInstanceOf(InvalidWaterMessageException.class);
    }

    @Test
    void rejectsPercentOutOfRange() {
        assertThatThrownBy(() -> service.ingest(new WaterMessage("t", T, 1000.0, 500.0, 101.0, 400.0, 30.0)))
                .isInstanceOf(InvalidWaterMessageException.class);
    }
}
