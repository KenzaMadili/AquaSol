package com.aquasol.irrigation.soil;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import com.aquasol.irrigation.service.FarmServiceClient;
import com.aquasol.irrigation.service.IrrigationWaterEventPublisher;
import com.aquasol.irrigation.service.ParcelCropServiceClient;
import com.aquasol.irrigation.service.SimulationServiceClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Humidite du sol des parcelles d'une ferme, avec le seuil "sol trop sec" de la recommandation.
 * La propriete est verifiee par le Farm Service (liste des parcelles avec le JWT de l'utilisateur).
 * Une parcelle sous le seuil declenche l'alerte SOIL_TOO_DRY.
 * Le seuil depend de la culture en cours de la parcelle (voir CropProfiles) ; seuil general sinon.
 */
@Service
public class SoilService {

    private final FarmServiceClient farms;
    private final SimulationServiceClient sensors;
    private final RecommendationPolicyProperties policy;
    private IrrigationWaterEventPublisher alerts;
    private ParcelCropServiceClient crops;

    public SoilService(FarmServiceClient farms, SimulationServiceClient sensors, RecommendationPolicyProperties policy) {
        this.farms = farms;
        this.sensors = sensors;
        this.policy = policy;
    }

    @Autowired(required = false)
    public void setAlerts(IrrigationWaterEventPublisher alerts) { this.alerts = alerts; }

    @Autowired(required = false)
    public void setCrops(ParcelCropServiceClient crops) { this.crops = crops; }

    public List<SoilParcelResponse> forFarm(Long farmId, String authorization) {
        List<SoilParcelResponse> result = new ArrayList<>();
        for (FarmServiceClient.ParcelInfo parcel : farms.listParcels(farmId, authorization)) {
            String cropName = activeCropName(farmId, parcel.id(), authorization);
            BigDecimal configured = policy == null ? null : policy.forCrop(cropName).getSoilMoistureThresholdPercent();
            Double threshold = configured == null ? null : configured.doubleValue();

            SimulationServiceClient.SoilMoistureInfo soil = null;
            try {
                soil = sensors.getSoilMoisture(parcel.id());
            } catch (ResponseStatusException exception) {
                if (exception.getStatusCode().value() != 404) throw exception;
            }
            if (soil == null || !Double.isFinite(soil.moisturePercent())) {
                result.add(new SoilParcelResponse(parcel.id(), parcel.name(), null, null, threshold, "NO_DATA", cropName));
                continue;
            }
            String status = threshold == null ? "NO_THRESHOLD" : soil.moisturePercent() < threshold ? "DRY" : "OK";
            if ("DRY".equals(status) && alerts != null) {
                alerts.publishSoilTooDry(farmId, parcel.id(), parcel.name(), soil.moisturePercent(), threshold,
                        soil.generatedAt());
            }
            result.add(new SoilParcelResponse(parcel.id(), parcel.name(), soil.moisturePercent(),
                    soil.generatedAt(), threshold, status, cropName));
        }
        return result;
    }

    /** Culture en cours ; si le Farm Service ne repond pas, la parcelle garde le seuil general. */
    private String activeCropName(Long farmId, Long parcelId, String authorization) {
        if (crops == null) {
            return null;
        }
        try {
            ParcelCropServiceClient.ParcelCropInfo crop =
                    ParcelCropServiceClient.activeCrop(crops.getParcelCrops(farmId, parcelId, authorization));
            return crop == null ? null : crop.cropName();
        } catch (ResponseStatusException exception) {
            return null;
        }
    }
}
