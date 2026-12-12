package com.aquasol.water.reservoir;

import java.time.Clock;
import java.util.List;

import com.aquasol.water.farm.FarmServiceClient;
import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WaterReservoirService {
    private final WaterReservoirRepository reservoirs;
    private final WaterMeasurementRepository measurements;
    private final FarmServiceClient farmClient;
    private final Clock clock;

    public WaterReservoirService(WaterReservoirRepository reservoirs,
                                 WaterMeasurementRepository measurements,
                                 FarmServiceClient farmClient,
                                 Clock clock) {
        this.reservoirs = reservoirs;
        this.measurements = measurements;
        this.farmClient = farmClient;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<WaterReservoirResponse> findForFarm(Long farmId, String authorization) {
        farmClient.verifyFarmAccess(farmId, authorization);
        return reservoirs.findByFarmIdOrderByTankIdAsc(farmId).stream()
                .map(WaterReservoirResponse::from).toList();
    }

    @Transactional
    public WaterReservoirResponse associate(String tankId, Long farmId, String authorization) {
        String normalizedTank = normalizeTankId(tankId);
        farmClient.verifyFarmAccess(farmId, authorization);
        WaterReservoir reservoir = reservoirs.findByTankId(normalizedTank)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Aucune mesure connue pour ce réservoir."));
        if (reservoir.getFarmId() != null && !reservoir.getFarmId().equals(farmId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce réservoir est déjà associé à une autre ferme.");
        }
        reservoir.associateWith(farmId, clock.instant());
        return WaterReservoirResponse.from(reservoirs.save(reservoir));
    }

    @Transactional
    public WaterReservoirResponse configure(String tankId, double capacityLiters,
                                           double safetyReserveLiters, String authorization) {
        String normalizedTank = normalizeTankId(tankId);
        if (!Double.isFinite(capacityLiters) || capacityLiters <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La capacité doit être positive.");
        }
        if (!Double.isFinite(safetyReserveLiters) || safetyReserveLiters < 0
                || safetyReserveLiters >= capacityLiters) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La réserve doit être positive ou nulle et inférieure à la capacité.");
        }
        WaterReservoir reservoir = reservoirs.findByTankId(normalizedTank)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservoir introuvable."));
        if (reservoir.getFarmId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Associez d'abord le réservoir à une ferme.");
        }
        farmClient.verifyFarmAccess(reservoir.getFarmId(), authorization);
        WaterMeasurement latest = measurements.findFirstByTankIdOrderByRecordedAtDesc(normalizedTank).orElse(null);
        if (latest != null && capacityLiters < latest.getLevelLiters()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La capacité ne peut pas être inférieure au niveau actuellement mesuré.");
        }
        reservoir.configure(capacityLiters, safetyReserveLiters, clock.instant());
        return WaterReservoirResponse.from(reservoirs.save(reservoir));
    }

    private static String normalizeTankId(String tankId) {
        if (tankId == null || tankId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tankId est obligatoire.");
        }
        return tankId.trim();
    }
}
