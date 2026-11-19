package com.aquasol.water.ingest;

import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Valide une mesure recue et l'enregistre (sans doublon). */
@Service
public class WaterIngestService {

    private static final Logger log = LoggerFactory.getLogger(WaterIngestService.class);

    private final WaterMeasurementRepository repository;

    public WaterIngestService(WaterMeasurementRepository repository) {
        this.repository = repository;
    }

    /** @return true si la mesure a ete enregistree, false si elle existait deja (message livre deux fois) */
    @Transactional
    public boolean ingest(WaterMessage m) {
        validate(m);
        String tankId = m.tankId().trim();
        if (repository.existsByTankIdAndRecordedAt(tankId, m.timestamp())) {
            log.debug("Mesure deja enregistree : {} {}", tankId, m.timestamp());
            return false;
        }
        repository.save(new WaterMeasurement(tankId, m.timestamp(), m.capacityLiters(),
                m.levelLiters(), m.levelPercent(), m.availableLiters(), m.consumptionLitersPerHour()));
        return true;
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
