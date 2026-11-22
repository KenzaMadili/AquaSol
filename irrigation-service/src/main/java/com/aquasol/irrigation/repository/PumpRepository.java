
package com.aquasol.irrigation.repository;

import com.aquasol.irrigation.entity.Pump;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PumpRepository extends JpaRepository<Pump, Long> {

    Optional<Pump> findByParcelId(Long parcelId);

    Optional<Pump> findByIdAndUserId(Long id, Long userId);

    Optional<Pump> findByParcelIdAndUserId(Long parcelId, Long userId);

    List<Pump> findByFarmIdAndUserIdOrderByIdAsc(
            Long farmId,
            Long userId
    );
}