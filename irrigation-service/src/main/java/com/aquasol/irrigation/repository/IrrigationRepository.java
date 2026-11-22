package com.aquasol.irrigation.repository;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.enums.IrrigationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IrrigationRepository extends JpaRepository<Irrigation, Long> {

    boolean existsByParcelIdAndStatus(Long parcelId, IrrigationStatus status);

    List<Irrigation> findByStatusAndPlannedDurationMinutesIsNotNull(IrrigationStatus status);

    Optional<Irrigation> findByIdAndUserId(Long id, Long userId);

    List<Irrigation> findByParcelIdAndUserIdOrderByStartedAtDesc(
            Long parcelId,
            Long userId
    );
}
