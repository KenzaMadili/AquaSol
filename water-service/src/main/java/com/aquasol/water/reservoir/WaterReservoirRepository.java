package com.aquasol.water.reservoir;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WaterReservoirRepository extends JpaRepository<WaterReservoir, Long> {
    Optional<WaterReservoir> findByTankId(String tankId);
    List<WaterReservoir> findByFarmIdOrderByTankIdAsc(Long farmId);
}
