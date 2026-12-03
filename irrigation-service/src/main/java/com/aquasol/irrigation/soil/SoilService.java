package com.aquasol.irrigation.soil;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import com.aquasol.irrigation.service.FarmServiceClient;
import com.aquasol.irrigation.service.IrrigationWaterEventPublisher;
import com.aquasol.irrigation.service.SimulationServiceClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Humidite du sol des parcelles d'une ferme, avec le seuil "sol trop sec" de la recommandation.
 * La propriete est verifiee par le Farm Service (liste des parcelles avec le JWT de l'utilisateur).
 * Une parcelle sous le seuil declenche l'alerte SOIL_TOO_DRY.
 */
@Service
public class SoilService {

    private final FarmServiceClient farms;
    private final SimulationServiceClient sensors;
    private final RecommendationPolicyProperties policy;
    private IrrigationWaterEventPublisher alerts;

    public SoilService(FarmServiceClient farms, SimulationServiceClient sensors, RecommendationPolicyProperties policy) {
        this.farms = farms;
        this.sensors = sensors;
        this.policy = policy;
    }

    @Autowired(required = false)
    public void setAlerts(IrrigationWaterEventPublisher alerts) { this.alerts = alerts; }

    public List<SoilParcelResponse> forFarm(Long farmId, String authorization) {
        BigDecimal configured = policy == null ? null : policy.getSoilMoistureThresholdPercent();
        Double threshold = configured == null ? null : configured.doubleValue();
        List<SoilParcelResponse> result = new ArrayList<>();
        for (FarmServiceClient.ParcelInfo parcel : farms.listParcels(farmId, authorization)) {
            SimulationServiceClient.SoilMoistureInfo soil = null;
            try {
                soil = sensors.getSoilMoisture(parcel.id());
            } catch (ResponseStatusException exception) {
                if (exception.getStatusCode().value() != 404) throw exception;
            }
            if (soil == null || !Double.isFinite(soil.moisturePercent())) {
                result.add(new SoilParcelResponse(parcel.id(), parcel.name(), null, null, threshold, "NO_DATA"));
                continue;
            }
            String status = threshold == null ? "NO_THRESHOLD" : soil.moisturePercent() < threshold ? "DRY" : "OK";
            if ("DRY".equals(status) && alerts != null) {
                alerts.publishSoilTooDry(farmId, parcel.id(), parcel.name(), soil.moisturePercent(), threshold,
                        soil.generatedAt());
            }
            result.add(new SoilParcelResponse(parcel.id(), parcel.name(), soil.moisturePercent(),
                    soil.generatedAt(), threshold, status));
        }
        return result;
    }
}
