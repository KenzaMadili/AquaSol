package com.aquasol.water.consumption;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IrrigationWaterConsumptionRepository extends JpaRepository<IrrigationWaterConsumption, Long> {
    boolean existsByIrrigationId(Long irrigationId);
    List<IrrigationWaterConsumption> findByFarmIdOrderByStartedAtDesc(Long farmId);
}
