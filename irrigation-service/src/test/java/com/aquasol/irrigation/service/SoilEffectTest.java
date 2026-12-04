package com.aquasol.irrigation.service;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SoilEffectTest {

    private static final String TOKEN = "Bearer farmer";
    private final RecommendationPolicyProperties policy = new RecommendationPolicyProperties();
    private final FarmServiceClient farms = mock(FarmServiceClient.class);
    private final ParcelCropServiceClient crops = mock(ParcelCropServiceClient.class);
    private SoilEffect effect;

    @BeforeEach
    void setUp() {
        policy.setSoilMoistureThresholdPercent(new BigDecimal("30"));
        policy.setMillimetersPerMoistureDeficitPoint(BigDecimal.ONE);
        effect = new SoilEffect(policy, farms, crops);
    }

    @Test
    void gainDependsOnTheAreaAndTheCrop() {
        // 10 L/min = 600 L/h ; tomate : 1,2 mm par point x 0,02 ha x 10 000 = 240 L par point -> 2,5 points/h
        assertThat(effect.gainPercentPerHour(new BigDecimal("0.02"), "Tomate")).isCloseTo(2.5, within(1e-9));
        // olivier : 0,6 mm par point x 0,03 ha x 10 000 = 180 L par point -> 3,33 points/h
        assertThat(effect.gainPercentPerHour(new BigDecimal("0.03"), "Olivier")).isCloseTo(600.0 / 180, within(1e-9));
        // sans culture : 1 mm par point x 0,02 ha x 10 000 = 200 L par point -> 3 points/h
        assertThat(effect.gainPercentPerHour(new BigDecimal("0.02"), null)).isCloseTo(3.0, within(1e-9));
        // une grande parcelle remonte beaucoup plus lentement
        assertThat(effect.gainPercentPerHour(new BigDecimal("3"), "Olivier")).isLessThan(0.04);
    }

    @Test
    void missingAreaOrDosageGivesNoGain() {
        assertThat(effect.gainPercentPerHour(null, "Tomate")).isNull();
        assertThat(effect.gainPercentPerHour(BigDecimal.ZERO, "Tomate")).isNull();
        policy.setMillimetersPerMoistureDeficitPoint(null);
        assertThat(effect.gainPercentPerHour(new BigDecimal("0.02"), "Tomate")).isNull();
    }

    @Test
    void readsTheAreaAndTheActiveCropOfTheParcel() {
        when(farms.getParcel(1L, 4L, TOKEN))
                .thenReturn(new FarmServiceClient.ParcelInfo(4L, 1L, "Nord", "Marrakech", new BigDecimal("0.02")));
        when(crops.getParcelCrops(1L, 4L, TOKEN)).thenReturn(List.of(new ParcelCropServiceClient.ParcelCropInfo(
                1L, 4L, "Tomate", null, null, "ACTIVE", Instant.EPOCH, Instant.EPOCH)));

        assertThat(effect.forParcel(1L, 4L, TOKEN)).isCloseTo(2.5, within(1e-9));
    }

    @Test
    void farmServiceFailureGivesNoGain() {
        when(farms.getParcel(1L, 4L, TOKEN)).thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(effect.forParcel(1L, 4L, TOKEN)).isNull();
    }
}
