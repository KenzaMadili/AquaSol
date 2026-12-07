package com.aquasol.irrigation.service;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

/**
 * Vitesse a laquelle un arrosage fait remonter l'humidite d'une parcelle, en points par heure.
 *
 * C'est la meme physique que la recommandation : 1 point d'humidite = (mm par point x besoin de la culture) mm d'eau
 * sur toute la parcelle, et 1 mm sur 1 ha = 10 000 L. Donc :
 *   points par heure = debit (L/h) / (mm par point x surface (ha) x 10 000).
 * Exemple : 10 L/min sur 200 m2 de tomate (1,2 mm par point) -> 600 / 240 = 2,5 points par heure.
 * Le simulateur applique cette vitesse : la duree conseillee ramene bien la parcelle a son seuil.
 * Renvoie null si la surface ou le dosage manque : le simulateur garde alors sa vitesse par defaut.
 */
@Component
public class SoilEffect {

    private static final double LITERS_PER_MM_HECTARE = 10_000.0;

    private final RecommendationPolicyProperties policy;
    private final FarmServiceClient farms;
    private final ParcelCropServiceClient crops;

    @Value("${alerts.irrigation.pump-flow-liters-per-minute:10}")
    private double flowLitersPerMinute = 10;

    public SoilEffect(RecommendationPolicyProperties policy, FarmServiceClient farms, ParcelCropServiceClient crops) {
        this.policy = policy;
        this.farms = farms;
        this.crops = crops;
    }

    /** Calcul pur, a partir de la surface et de la culture. */
    public Double gainPercentPerHour(BigDecimal areaHectares, String cropName) {
        if (policy == null || areaHectares == null || areaHectares.signum() <= 0) {
            return null;
        }
        BigDecimal millimetersPerPoint = policy.forCrop(cropName).getMillimetersPerMoistureDeficitPoint();
        if (millimetersPerPoint == null || millimetersPerPoint.signum() <= 0 || !(flowLitersPerMinute > 0)) {
            return null;
        }
        double litersPerPoint = millimetersPerPoint.doubleValue() * areaHectares.doubleValue() * LITERS_PER_MM_HECTARE;
        return flowLitersPerMinute * 60.0 / litersPerPoint;
    }

    /** Lit la surface et la culture en cours de la parcelle ; null si le Farm Service ne repond pas. */
    public Double forParcel(Long farmId, Long parcelId, String authorization) {
        try {
            FarmServiceClient.ParcelInfo parcel = farms.getParcel(farmId, parcelId, authorization);
            if (parcel == null) {
                return null;
            }
            ParcelCropServiceClient.ParcelCropInfo crop = crops == null ? null
                    : ParcelCropServiceClient.activeCrop(crops.getParcelCrops(farmId, parcelId, authorization));
            return gainPercentPerHour(parcel.areaHectares(), crop == null ? null : crop.cropName());
        } catch (ResponseStatusException exception) {
            return null;
        }
    }
}
