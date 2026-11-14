package com.aquasol.water.measurement;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WaterMeasurementRepository extends JpaRepository<WaterMeasurement, Long> {

    Optional<WaterMeasurement> findFirstByOrderByRecordedAtDesc();

    Optional<WaterMeasurement> findFirstByTankIdOrderByRecordedAtDesc(String tankId);

    boolean existsByTankIdAndRecordedAt(String tankId, Instant recordedAt);

    /** Les mesures les plus recentes de la periode (le Pageable limite le nombre de lignes). */
    List<WaterMeasurement> findByTankIdAndRecordedAtBetweenOrderByRecordedAtDesc(
            String tankId, Instant from, Instant to, Pageable pageable);

    /** Mesures de la periode, de la plus ancienne a la plus recente. */
    List<WaterMeasurement> findByTankIdAndRecordedAtBetweenOrderByRecordedAtAsc(
            String tankId, Instant from, Instant to, Pageable pageable);
}
