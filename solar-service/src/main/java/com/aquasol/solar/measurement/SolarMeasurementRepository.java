package com.aquasol.solar.measurement;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.aquasol.solar.measurement.MeasurementType;

import java.time.Instant;
import java.util.Optional;

public interface SolarMeasurementRepository extends JpaRepository<SolarMeasurement, String> {
    Optional<SolarMeasurement> findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
            String installationId, MeasurementType measurementType);
    Optional<SolarMeasurement> findFirstByInstallation_InstallationIdAndMeasurementTypeAndMeasuredAtLessThanEqualOrderByMeasuredAtDesc(
            String installationId, MeasurementType measurementType, Instant end);
    Optional<SolarMeasurement> findFirstByInstallation_InstallationIdOrderByMeasuredAtDesc(String installationId);
    Page<SolarMeasurement> findByInstallation_InstallationIdAndMeasuredAtBetween(
            String installationId, Instant from, Instant to, Pageable pageable);
    Page<SolarMeasurement> findByInstallation_InstallationIdAndMeasurementTypeAndMeasuredAtBetween(
            String installationId, MeasurementType measurementType, Instant from, Instant to, Pageable pageable);
    boolean existsByInstallation_InstallationId(String installationId);

    @Query("select coalesce(sum(m.value), 0) from SolarMeasurement m where m.installation.installationId = :installationId and m.measurementType = com.aquasol.solar.measurement.MeasurementType.ENERGY and m.measuredAt between :from and :to")
    double sumProducedEnergy(@Param("installationId") String installationId,
                             @Param("from") Instant from, @Param("to") Instant to);

    @Query("select sum(m.value) from SolarMeasurement m where m.installation.installationId = :installationId and m.measurementType = com.aquasol.solar.measurement.MeasurementType.CONSUMPTION and m.measuredAt between :from and :to")
    Optional<Double> sumConsumedEnergy(@Param("installationId") String installationId,
                                       @Param("from") Instant from, @Param("to") Instant to);

    @Query("select min(m.measuredAt) from SolarMeasurement m where m.installation.installationId = :installationId and m.measurementType = com.aquasol.solar.measurement.MeasurementType.ENERGY")
    Optional<Instant> findFirstEnergyTime(@Param("installationId") String installationId);
}
