
package com.aquasol.irrigation.repository;

import com.aquasol.irrigation.entity.IrrigationSchedule;
import com.aquasol.irrigation.enums.IrrigationScheduleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IrrigationScheduleRepository
        extends JpaRepository<IrrigationSchedule, Long> {

    Optional<IrrigationSchedule> findByIdAndUserId(
            Long id,
            Long userId
    );

    List<IrrigationSchedule> findByParcelIdAndUserIdOrderByScheduledAtDesc(
            Long parcelId,
            Long userId
    );

    List<IrrigationSchedule> findByParcelIdAndStatusIn(
            Long parcelId,
            Collection<IrrigationScheduleStatus> statuses
    );

    List<IrrigationSchedule> findByStatusAndScheduledAtLessThanEqual(
            IrrigationScheduleStatus status,
            Instant scheduledAt
    );

    List<IrrigationSchedule> findByStatus(
            IrrigationScheduleStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM IrrigationSchedule s WHERE s.id = :id")
    Optional<IrrigationSchedule> findByIdForUpdate(
            @Param("id") Long id
    );
}