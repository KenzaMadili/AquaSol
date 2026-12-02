package com.aquasol.water.ingest;

import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.reservoir.WaterReservoir;
import com.aquasol.water.reservoir.WaterReservoirRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.Map;

/** Valide une mesure recue et l'enregistre (sans doublon). */
@Service
public class WaterIngestService {

    private static final Logger log = LoggerFactory.getLogger(WaterIngestService.class);

    private final WaterMeasurementRepository repository;
    private final WaterReservoirRepository reservoirs;
    private com.aquasol.water.alert.AlertEventPublisher alertPublisher;
    @Value("${water.alerts.low-level-percent:40}") private double lowLevelPercent;
    @Value("${water.alerts.critical-level-percent:30}") private double criticalLevelPercent;
    @Value("${water.alerts.high-consumption-liters-per-hour:300}") private double highConsumptionLitersPerHour;

    public WaterIngestService(WaterMeasurementRepository repository, WaterReservoirRepository reservoirs) {
        this.repository = repository;
        this.reservoirs = reservoirs;
    }

    @Autowired
    public void setAlertPublisher(com.aquasol.water.alert.AlertEventPublisher publisher) { this.alertPublisher = publisher; }

    /** @return true si la mesure a ete enregistree, false si elle existait deja (message livre deux fois) */
    @Transactional
    public boolean ingest(WaterMessage m) {
        validate(m);
        String tankId = m.tankId().trim();
        if (repository.existsByTankIdAndRecordedAt(tankId, m.timestamp())) {
            log.debug("Mesure deja enregistree : {} {}", tankId, m.timestamp());
            return false;
        }
        WaterReservoir reservoir = reservoirs.findByTankId(tankId).orElseGet(() -> reservoirs.save(new WaterReservoir(
                tankId, m.capacityLiters(), Math.max(0, m.levelLiters() - m.availableLiters()), m.timestamp())));
        WaterMeasurement previous = repository.findFirstByTankIdAndRecordedAtBeforeOrderByRecordedAtDesc(
                tankId, m.timestamp()).orElse(null);
        repository.save(new WaterMeasurement(tankId, m.timestamp(), m.capacityLiters(),
                m.levelLiters(), m.levelPercent(), m.availableLiters(), m.consumptionLitersPerHour()));
        publishCrossingAlerts(reservoir, previous, m);
        return true;
    }

    private void publishCrossingAlerts(WaterReservoir reservoir, WaterMeasurement previous, WaterMessage current) {
        if (alertPublisher == null || reservoir.getFarmId() == null) return;
        boolean low = current.levelPercent() < lowLevelPercent;
        boolean critical = current.levelPercent() < criticalLevelPercent;
        boolean safety = current.levelLiters() <= reservoir.getSafetyReserveLiters();
        boolean previousLow = previous != null && previous.getLevelPercent() < lowLevelPercent;
        boolean previousCritical = previous != null && previous.getLevelPercent() < criticalLevelPercent;
        boolean previousSafety = previous != null && previous.getLevelLiters() <= reservoir.getSafetyReserveLiters();
        boolean unusualConsumption = current.consumptionLitersPerHour() > highConsumptionLitersPerHour;
        boolean previousUnusual = previous != null
                && previous.getConsumptionLitersPerHour() > highConsumptionLitersPerHour;
        if (low && !critical && !previousLow) publish(reservoir, current, "WATER_LEVEL_LOW", "MEDIUM",
                "Low water level: reservoir below " + lowLevelPercent + "%.", Map.of("levelPercent", Double.toString(current.levelPercent())));
        if (critical && !previousCritical) publish(reservoir, current, "WATER_LEVEL_CRITICAL", "CRITICAL",
                "Critical water level: reservoir below " + criticalLevelPercent + "%.", Map.of("levelPercent", Double.toString(current.levelPercent())));
        if (safety && !previousSafety) publish(reservoir, current, "SAFETY_RESERVE_REACHED", "CRITICAL",
                "Safety water reserve reached.", Map.of("levelLiters", Double.toString(current.levelLiters()),
                        "safetyReserveLiters", Double.toString(reservoir.getSafetyReserveLiters())));
        if (unusualConsumption && !previousUnusual) publish(reservoir, current, "ABNORMAL_CONSUMPTION", "HIGH",
                "Unusually high water consumption detected.", Map.of(
                        "consumptionLitersPerHour", Double.toString(current.consumptionLitersPerHour()),
                        "thresholdLitersPerHour", Double.toString(highConsumptionLitersPerHour)));
    }

    private void publish(WaterReservoir reservoir, WaterMessage m, String type, String severity,
                         String message, Map<String, String> metadata) {
        Runnable task = () -> alertPublisher.publish(reservoir.getFarmId(),
                "water:" + reservoir.getTankId() + ":" + type + ":" + m.timestamp(), type, severity,
                message, m.timestamp(), metadata);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { task.run(); }
            });
        } else task.run();
    }

    private void validate(WaterMessage m) {
        if (m == null) {
            throw new InvalidWaterMessageException("Message vide");
        }
        if (m.tankId() == null || m.tankId().isBlank()) {
            throw new InvalidWaterMessageException("tankId obligatoire");
        }
        if (m.timestamp() == null) {
            throw new InvalidWaterMessageException("timestamp obligatoire");
        }
        if (m.capacityLiters() == null || m.levelLiters() == null || m.levelPercent() == null
                || m.availableLiters() == null || m.consumptionLitersPerHour() == null) {
            throw new InvalidWaterMessageException("Champ numerique manquant");
        }
        if (m.capacityLiters() <= 0) {
            throw new InvalidWaterMessageException("capacityLiters doit etre > 0");
        }
        if (m.levelLiters() < 0 || m.levelLiters() > m.capacityLiters()) {
            throw new InvalidWaterMessageException("levelLiters hors de [0, capacite]");
        }
        if (m.levelPercent() < 0 || m.levelPercent() > 100) {
            throw new InvalidWaterMessageException("levelPercent hors de [0, 100]");
        }
        if (m.availableLiters() < 0 || m.availableLiters() > m.levelLiters()) {
            throw new InvalidWaterMessageException("availableLiters incoherent");
        }
        if (m.consumptionLitersPerHour() < 0) {
            throw new InvalidWaterMessageException("consumptionLitersPerHour doit etre >= 0");
        }
    }
}
