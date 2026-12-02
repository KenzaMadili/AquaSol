package com.aquasol.irrigation.soil;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import com.aquasol.irrigation.service.FarmServiceClient;
import com.aquasol.irrigation.service.IrrigationWaterEventPublisher;
import com.aquasol.irrigation.service.SimulationServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SoilServiceTest {

    private static final String TOKEN = "Bearer farmer";
    private static final Instant AT = Instant.parse("2026-12-02T10:00:00Z");

    private final FarmServiceClient farms = mock(FarmServiceClient.class);
    private final SimulationServiceClient sensors = mock(SimulationServiceClient.class);
    private final IrrigationWaterEventPublisher alerts = mock(IrrigationWaterEventPublisher.class);
    private final RecommendationPolicyProperties policy = new RecommendationPolicyProperties();
    private SoilService service;

    @BeforeEach
    void setUp() {
        policy.setSoilMoistureThresholdPercent(new BigDecimal("30"));
        service = new SoilService(farms, sensors, policy);
        service.setAlerts(alerts);
    }

    private static FarmServiceClient.ParcelInfo parcel(long id, String name) {
        return new FarmServiceClient.ParcelInfo(id, 1L, name, "Nord", new BigDecimal("2"));
    }

    @Test
    void classifiesEachParcelAgainstTheThreshold() {
        when(farms.listParcels(1L, TOKEN)).thenReturn(List.of(parcel(4, "P1"), parcel(5, "P2")));
        when(sensors.getSoilMoisture(4L)).thenReturn(new SimulationServiceClient.SoilMoistureInfo(4L, 18.5, AT));
        when(sensors.getSoilMoisture(5L)).thenReturn(new SimulationServiceClient.SoilMoistureInfo(5L, 41.0, AT));

        List<SoilParcelResponse> result = service.forFarm(1L, TOKEN);

        assertThat(result).extracting(SoilParcelResponse::status).containsExactly("DRY", "OK");
        assertThat(result.get(0).thresholdPercent()).isEqualTo(30.0);
        verify(alerts).publishSoilTooDry(1L, 4L, "P1", 18.5, 30.0, AT);
        verify(alerts, never()).publishSoilTooDry(anyLong(), org.mockito.ArgumentMatchers.eq(5L), anyString(),
                anyDouble(), anyDouble(), any());
    }

    @Test
    void parcelWithoutMeasurementIsShownAsNoData() {
        when(farms.listParcels(1L, TOKEN)).thenReturn(List.of(parcel(4, "P1")));
        when(sensors.getSoilMoisture(4L)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        assertThat(service.forFarm(1L, TOKEN)).singleElement()
                .extracting(SoilParcelResponse::status).isEqualTo("NO_DATA");
    }

    @Test
    void withoutConfiguredThresholdNoParcelIsCalledDry() {
        policy.setSoilMoistureThresholdPercent(null);
        when(farms.listParcels(1L, TOKEN)).thenReturn(List.of(parcel(4, "P1")));
        when(sensors.getSoilMoisture(4L)).thenReturn(new SimulationServiceClient.SoilMoistureInfo(4L, 5.0, AT));

        assertThat(service.forFarm(1L, TOKEN)).singleElement()
                .extracting(SoilParcelResponse::status).isEqualTo("NO_THRESHOLD");
        verify(alerts, never()).publishSoilTooDry(anyLong(), anyLong(), anyString(), anyDouble(), anyDouble(), any());
    }

    @Test
    void anotherFarmersFarmIsRefusedByTheFarmService() {
        when(farms.listParcels(9L, TOKEN)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> service.forFarm(9L, TOKEN)).isInstanceOf(ResponseStatusException.class);
    }
}
