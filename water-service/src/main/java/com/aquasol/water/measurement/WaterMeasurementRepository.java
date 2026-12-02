package com.aquasol.water.measurement;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WaterMeasurementRepository extends JpaRepository<WaterMeasurement, Long> {

    Optional<WaterMeasurement> findFirstByOrderByRecordedAtDesc();

    Optional<WaterMeasurement> findFirstByTankIdOrderByRecordedAtDesc(String tankId);

    Optional<WaterMeasurement> findFirstByTankIdAndRecordedAtBeforeOrderByRecordedAtDesc(String tankId, Instant recordedAt);

    boolean existsByTankIdAndRecordedAt(String tankId, Instant recordedAt);

    /** Nombre de mesures de la periode (pour echantillonner l'historique). */
    long countByTankIdAndRecordedAtBetween(String tankId, Instant from, Instant to);

    /** Mesures de la periode, de la plus ancienne a la plus recente. */
    List<WaterMeasurement> findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
            String tankId, Instant from, Instant to, Pageable pageable);
}
