package com.aquasol.water.consumption;

import java.util.List;
import com.aquasol.water.farm.FarmServiceClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IrrigationConsumptionQueryService {
    private final IrrigationWaterConsumptionRepository repository;
    private final FarmServiceClient farms;
    public IrrigationConsumptionQueryService(IrrigationWaterConsumptionRepository repository, FarmServiceClient farms) {
        this.repository = repository; this.farms = farms;
    }
    @Transactional(readOnly = true)
    public List<IrrigationConsumptionResponse> forFarm(Long farmId, String authorization) {
        farms.verifyFarmAccess(farmId, authorization);
        return repository.findByFarmIdOrderByStartedAtDesc(farmId).stream().map(IrrigationConsumptionResponse::from).toList();
    }
}
