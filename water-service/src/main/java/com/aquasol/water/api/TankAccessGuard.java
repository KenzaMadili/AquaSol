package com.aquasol.water.api;

import com.aquasol.water.farm.FarmServiceClient;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.reservoir.WaterReservoir;
import com.aquasol.water.reservoir.WaterReservoirRepository;
import org.springframework.stereotype.Component;

/**
 * Verifie qu'un agriculteur ne lit ou ne commande que la cuve de sa propre ferme (pas d'IDOR).
 *
 * - cuve rattachee a une ferme : le farm-service doit confirmer que la ferme appartient a l'utilisateur
 *   (il renvoie 404 / 403 sinon, que l'on propage) ;
 * - cuve pas encore rattachee : lecture permise, sinon l'agriculteur ne pourrait pas la voir pour la rattacher.
 */
@Component
public class TankAccessGuard {

    private final WaterReservoirRepository reservoirs;
    private final WaterMeasurementRepository measurements;
    private final FarmServiceClient farmClient;

    public TankAccessGuard(WaterReservoirRepository reservoirs, WaterMeasurementRepository measurements,
                           FarmServiceClient farmClient) {
        this.reservoirs = reservoirs;
        this.measurements = measurements;
        this.farmClient = farmClient;
    }

    /**
     * @param tankId cuve demandee, ou null pour "la cuve de la mesure la plus recente"
     * @return l'identifiant de cuve reellement utilise (null s'il n'existe encore aucune mesure)
     */
    public String verify(String tankId, String authorization) {
        String resolved = tankId != null && !tankId.isBlank()
                ? tankId.trim()
                : measurements.findFirstByOrderByRecordedAtDesc().map(m -> m.getTankId()).orElse(null);
        if (resolved == null) {
            return null; // aucune mesure : le service de lecture renverra 404
        }
        Long farmId = reservoirs.findByTankId(resolved).map(WaterReservoir::getFarmId).orElse(null);
        if (farmId != null) {
            farmClient.verifyFarmAccess(farmId, authorization);
        }
        return resolved;
    }
}
