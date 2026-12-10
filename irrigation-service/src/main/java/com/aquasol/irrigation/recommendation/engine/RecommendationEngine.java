package com.aquasol.irrigation.recommendation.engine;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import com.aquasol.irrigation.recommendation.dto.RecommendationDataSnapshot;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/** Pure decision rules. It has no Spring, persistence, HTTP, or controller dependency. */
@Component
public class RecommendationEngine {

    // 1 mm of water over 1 hectare equals 10,000 litres.
    private static final BigDecimal LITERS_PER_MILLIMETRE_HECTARE = new BigDecimal("10000");

    public Decision evaluate(
            RecommendationDataSnapshot facts,
            RecommendationPolicyProperties policy,
            Instant now) {

        if (facts == null || !facts.soilAvailable() || facts.soilMoisturePercent() == null
                || facts.soilMeasurementAt() == null) {
            return insufficient("La dernière mesure d'humidité du sol est indisponible.");
        }
        // Seuil et besoin en eau propres a la culture de la parcelle (reglages generaux si culture inconnue)
        if (policy != null) {
            policy = policy.forCrop(facts.cropName());
        }
        if (policy == null || policy.getMaximumSoilMeasurementAge() == null
                || policy.getMaximumSoilMeasurementAge().isNegative()) {
            return insufficient("La durée de validité de la mesure du sol est mal configurée.");
        }
        if (facts.soilMeasurementAt().isAfter(now)
                || facts.soilMeasurementAt().plus(policy.getMaximumSoilMeasurementAge()).isBefore(now)) {
            return insufficient("La mesure d'humidité du sol est trop ancienne ou datée dans le futur.");
        }
        if (policy.getSoilMoistureThresholdPercent() == null) {
            return insufficient("Le seuil d'humidité n'est pas configuré ; il doit être validé par l'équipe.");
        }
        if (!isPercent(facts.soilMoisturePercent()) || !isPercent(policy.getSoilMoistureThresholdPercent())) {
            return insufficient("L'humidité mesurée ou le seuil configuré est invalide.");
        }
        if (facts.areaHectares() == null || facts.areaHectares().signum() <= 0) {
            return insufficient("La surface de la parcelle est indisponible.");
        }

        boolean rainfallRuleConfigured = policy.isRainfallRuleConfigured();
        if (policy.getMaximumWeatherAge() == null || policy.getMaximumWeatherAge().isNegative()
                || (policy.getRainProbabilityThresholdPercent() != null
                && (policy.getRainProbabilityThresholdPercent() < 0 || policy.getRainProbabilityThresholdPercent() > 100))
                || (policy.getRainPrecipitationThresholdMm() != null
                && policy.getRainPrecipitationThresholdMm().signum() < 0)) {
            return insufficient("Les réglages météo sont invalides.");
        }
        if (rainfallRuleConfigured && !isFreshForecast(facts, policy, now)) {
            return insufficient("La prévision météo est indisponible ou trop ancienne.");
        }

        boolean needed = facts.soilMoisturePercent().compareTo(policy.getSoilMoistureThresholdPercent()) < 0;
        String weatherContext = weatherContext(facts);
        if (!needed) {
            return new Decision(true, false, null, null,
                    "Humidité du sol : " + facts.soilMoisturePercent()
                            + " %, au-dessus du seuil de "
                            + thresholdText(policy, facts) + "." + weatherContext,
                    RecommendationStatus.READY);
        }

        if (rainfallRuleConfigured
                && facts.forecastPrecipitationProbabilityPercent() >= policy.getRainProbabilityThresholdPercent()
                && facts.forecastPrecipitationAmountMm().compareTo(policy.getRainPrecipitationThresholdMm()) >= 0) {
            return new Decision(true, false, null, null,
                    "Sol sous le seuil, mais de la pluie est prévue : irrigation différée." + weatherContext,
                    RecommendationStatus.READY);
        }

        BigDecimal deficit = policy.getSoilMoistureThresholdPercent().subtract(facts.soilMoisturePercent());
        Double volumeLiters = null;
        Integer durationMinutes = null;
        if (policy.getMillimetersPerMoistureDeficitPoint() != null
                && policy.getMillimetersPerMoistureDeficitPoint().signum() > 0) {
            BigDecimal waterDepthMm = deficit.multiply(policy.getMillimetersPerMoistureDeficitPoint());
            BigDecimal volume = waterDepthMm.multiply(facts.areaHectares())
                    .multiply(LITERS_PER_MILLIMETRE_HECTARE).setScale(3, RoundingMode.HALF_UP);
            volumeLiters = volume.doubleValue();
            if (policy.getPumpFlowLitersPerMinute() != null
                    && policy.getPumpFlowLitersPerMinute().signum() > 0) {
                durationMinutes = volume.divide(policy.getPumpFlowLitersPerMinute(), 0, RoundingMode.CEILING).intValue();
            }
        }

        if (volumeLiters != null) {
            if (facts.waterTankId() == null || facts.availableWaterLiters() == null || facts.waterMeasuredAt() == null) {
                return insufficient("Aucun volume ne peut être proposé sans mesure de la cuve de la ferme.");
            }
            if (policy.getMaximumWaterMeasurementAge() == null
                    || policy.getMaximumWaterMeasurementAge().isNegative()) {
                return insufficient("La durée de validité de la mesure d'eau est mal configurée.");
            }
            if (facts.waterMeasuredAt().isAfter(now)
                    || facts.waterMeasuredAt().plus(policy.getMaximumWaterMeasurementAge()).isBefore(now)) {
                return insufficient("La mesure de la cuve est trop ancienne ou datée dans le futur.");
            }
            if (facts.availableWaterLiters() < volumeLiters) {
                return insufficient("Le volume nécessaire dépasse l'eau disponible hors réserve.");
            }
        }
        String suggestion = volumeLiters == null
                ? " Volume et durée non calculés : réglages hydriques non configurés."
                : " Volume conseillé : " + volumeLiters + " L."
                + (durationMinutes == null ? " Durée non calculée : débit de pompe non configuré."
                : " Durée conseillée : " + durationMinutes + " min.");
        return new Decision(true, true, durationMinutes, volumeLiters,
                "Humidité du sol : " + facts.soilMoisturePercent()
                        + " %, sous le seuil de "
                        + thresholdText(policy, facts) + ". Irrigation conseillée, sans démarrage automatique."
                        + suggestion + weatherContext,
                RecommendationStatus.READY);
    }

    private static boolean isFreshForecast(
            RecommendationDataSnapshot facts,
            RecommendationPolicyProperties policy,
            Instant now) {
        return facts.weatherAvailable() && facts.weatherRetrievedAt() != null
                && !facts.weatherRetrievedAt().isAfter(now)
                && !facts.weatherRetrievedAt().plus(policy.getMaximumWeatherAge()).isBefore(now)
                && facts.forecastPrecipitationProbabilityPercent() != null
                && facts.forecastPrecipitationAmountMm() != null;
    }

    /** "35 % (Tomate)" quand le seuil vient de la culture, sinon "30 %". */
    private static String thresholdText(RecommendationPolicyProperties policy, RecommendationDataSnapshot facts) {
        return policy.getSoilMoistureThresholdPercent() + " %"
                + CropProfiles.find(facts.cropName()).map(profile -> " (" + profile.label() + ")").orElse("");
    }

    private static boolean isPercent(BigDecimal value) {
        return value != null && value.signum() >= 0 && value.compareTo(new BigDecimal("100")) <= 0;
    }

    private static String weatherContext(RecommendationDataSnapshot facts) {
        String weather = facts.weatherAvailable()
                ? " Météo : " + facts.weatherSummary() + "."
                : " Pas de prévision météo.";
        return weather + solarContext(facts) + cropContext(facts) + waterContext(facts);
    }

    private static String cropContext(RecommendationDataSnapshot facts) {
        if (facts.cropName() == null) {
            return " Aucune culture en cours.";
        }
        return " Culture : " + facts.cropName() + ".";
    }

    private static String waterContext(RecommendationDataSnapshot facts) {
        if (facts.waterTankId() == null || facts.availableWaterLiters() == null || facts.waterMeasuredAt() == null) {
            return " Pas de mesure de la cuve.";
        }
        return " Cuve " + facts.waterTankId() + " : " + Math.round(facts.availableWaterLiters())
                + " L disponibles hors réserve (" + ReadableTime.of(facts.waterMeasuredAt()) + ").";
    }
    private static String solarContext(RecommendationDataSnapshot facts) {
        String status = facts.solarStatus() == null ? "UNAVAILABLE" : facts.solarStatus();
        if ("AVAILABLE".equals(status) && facts.solarCurrentPowerWatts() != null) {
            if (facts.solarCurrentPowerWatts() <= 0) {
                return " Pas de production solaire en ce moment : préférez irriguer en journée.";
            }
            return " Solaire : " + facts.solarCurrentPowerWatts() + " W.";
        }
        if ("STALE".equals(status)) return " Données solaires périmées.";
        if ("PARTIAL".equals(status)) return " Données solaires partielles.";
        if ("NO_DATA".equals(status)) return " Pas de donnée solaire pour cette ferme.";
        return " Service solaire indisponible.";
    }

    private static Decision insufficient(String reason) {
        return new Decision(false, false, null, null, reason, RecommendationStatus.INSUFFICIENT_DATA);
    }

    public record Decision(
            boolean calculable,
            boolean irrigationNeeded,
            Integer suggestedDurationMinutes,
            Double suggestedWaterVolumeLiters,
            String reason,
            RecommendationStatus status) {}
}
