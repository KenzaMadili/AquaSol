package com.aquasol.water.consumption;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.reservoir.WaterReservoir;
import com.aquasol.water.reservoir.WaterReservoirRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.Map;

@Service
public class IrrigationConsumptionSyncService {
    private static final Logger log = LoggerFactory.getLogger(IrrigationConsumptionSyncService.class);
    private final IrrigationWaterConsumptionRepository records;
    private final WaterReservoirRepository reservoirs;
    private final WaterMeasurementRepository measurements;
    private final Clock clock;
    private com.aquasol.water.alert.AlertEventPublisher alertPublisher;
    @Value("${water.alerts.irrigation-flow-liters-per-minute:10}") private double expectedFlowLitersPerMinute = 10;
    @Value("${water.alerts.excessive-irrigation-multiplier:1.5}") private double excessiveMultiplier = 1.5;
    public IrrigationConsumptionSyncService(IrrigationWaterConsumptionRepository records, WaterReservoirRepository reservoirs,
                                             WaterMeasurementRepository measurements, Clock clock) {
        this.records = records; this.reservoirs = reservoirs; this.measurements = measurements; this.clock = clock;
    }
    @Autowired
    public void setAlertPublisher(com.aquasol.water.alert.AlertEventPublisher publisher) { this.alertPublisher = publisher; }
    @Transactional
    public void synchronize(IrrigationConsumptionEvent event) {
        if (event == null || event.irrigationId() == null || event.farmId() == null || event.startedAt() == null
                || event.stoppedAt() == null || !event.startedAt().isBefore(event.stoppedAt())) {
            log.warn("Rejected invalid irrigation consumption event: {}", event); return;
        }
        if (records.existsByIrrigationId(event.irrigationId())) { log.info("Duplicate irrigation consumption ignored: {}", event.irrigationId()); return; }
        WaterReservoir reservoir = reservoirs.findByFarmIdOrderByTankIdAsc(event.farmId()).stream().findFirst().orElse(null);
        if (reservoir == null) { log.warn("Consumption sync skipped: farm {} has no associated reservoir", event.farmId()); return; }
        List<WaterMeasurement> rows = measurements.findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
                reservoir.getTankId(), event.startedAt(), event.stoppedAt(), org.springframework.data.domain.PageRequest.of(0, 10000));
        if (rows.size() < 2) {
            records.save(new IrrigationWaterConsumption(event, reservoir.getTankId(), null, "NO_SENSOR_WINDOW", clock.instant()));
            log.warn("No sensor window for irrigation {} ({} measurements)", event.irrigationId(), rows.size()); return;
        }
        double liters = 0;
        for (int i = 1; i < rows.size(); i++) {
            WaterMeasurement a = rows.get(i - 1), b = rows.get(i);
            double hours = Duration.between(a.getRecordedAt(), b.getRecordedAt()).toMillis() / 3_600_000d;
            liters += (a.getConsumptionLitersPerHour() + b.getConsumptionLitersPerHour()) / 2d * hours;
        }
        records.save(new IrrigationWaterConsumption(event, reservoir.getTankId(), liters, "SYNCHRONIZED", clock.instant()));
        log.info("Synchronized irrigation {} consumption: {} L", event.irrigationId(), liters);
        double durationMinutes = Duration.between(event.startedAt(), event.stoppedAt()).toMillis() / 60_000d;
        double expectedMaximum = durationMinutes * expectedFlowLitersPerMinute * excessiveMultiplier;
        if (alertPublisher != null && liters > expectedMaximum) {
            double consumedLiters = liters;
            Runnable publish = () -> alertPublisher.publish(event.farmId(),
                    "water:irrigation:" + event.irrigationId() + ":excessive-consumption",
                    "EXCESSIVE_IRRIGATION_CONSUMPTION", "MEDIUM",
                    "Irrigation water consumption exceeded the configured expected amount.", event.stoppedAt(),
                    Map.of("irrigationId", event.irrigationId().toString(), "consumedLiters", Double.toString(consumedLiters),
                            "expectedMaximumLiters", Double.toString(expectedMaximum),
                            "expectedFlowLitersPerMinute", Double.toString(expectedFlowLitersPerMinute)));
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void afterCommit() { publish.run(); }
                });
            } else publish.run();
        }
    }
}
