package com.aquasol.water.alert;

import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.reservoir.WaterReservoirRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@Component
public class WaterSensorHealthScheduler {
    private final WaterReservoirRepository reservoirs;
    private final WaterMeasurementRepository measurements;
    private final AlertEventPublisher alerts;
    private final Duration staleAfter;

    public WaterSensorHealthScheduler(WaterReservoirRepository reservoirs, WaterMeasurementRepository measurements,
            AlertEventPublisher alerts, @Value("${water.alerts.sensor-stale-after:PT15M}") Duration staleAfter) {
        this.reservoirs = reservoirs; this.measurements = measurements; this.alerts = alerts;
        this.staleAfter = staleAfter;
    }

    @Scheduled(fixedDelayString = "${water.alerts.sensor-scan-interval-ms:300000}", initialDelay = 15000)
    public void checkSensors() {
        Instant now = Instant.now();
        reservoirs.findAll().stream().filter(reservoir -> reservoir.getFarmId() != null).forEach(reservoir -> {
            var latest = measurements.findFirstByTankIdOrderByRecordedAtDesc(reservoir.getTankId());
            Instant lastAt = latest.map(m -> m.getRecordedAt()).orElse(null);
            if (lastAt == null || lastAt.isBefore(now.minus(staleAfter))) {
                String eventId = "water:sensor-stale:" + reservoir.getTankId() + ":" + (lastAt == null ? "no-reading" : lastAt);
                alerts.publish(reservoir.getFarmId(), eventId, "WATER_SENSOR_STALE", "MEDIUM",
                        "Water sensor has not reported a measurement for " + staleAfter + ".", now,
                        Map.of("tankId", reservoir.getTankId(), "lastMeasurementAt", lastAt == null ? "never" : lastAt.toString()));
            }
        });
    }
}
