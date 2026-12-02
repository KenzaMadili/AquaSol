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
        if (policy == null || policy.getMaximumSoilMeasurementAge() == null
                || policy.getMaximumSoilMeasurementAge().isNegative()) {
            return insufficient("La durée maximale de validité de la mesure du sol est mal configurée.");
        }
        if (facts.soilMeasurementAt().isAfter(now)
                || facts.soilMeasurementAt().plus(policy.getMaximumSoilMeasurementAge()).isBefore(now)) {
            return insufficient("La mesure d'humidité du sol est trop ancienne ou datée dans le futur.");
        }
        if (policy.getSoilMoistureThresholdPercent() == null) {
            return insufficient("Le seuil agronomique d'humidité n'est pas configuré ; il doit être validé par l'équipe.");
        }
        if (!isPercent(facts.soilMoisturePercent()) || !isPercent(policy.getSoilMoistureThresholdPercent())) {
            return insufficient("Les pourcentages d'humidité ou le seuil configuré sont invalides.");
        }
        if (facts.areaHectares() == null || facts.areaHectares().signum() <= 0) {
            return insufficient("La superficie de la parcelle est indisponible.");
        }

        boolean rainfallRuleConfigured = policy.isRainfallRuleConfigured();
        if (policy.getMaximumWeatherAge() == null || policy.getMaximumWeatherAge().isNegative()
                || (policy.getRainProbabilityThresholdPercent() != null
                && (policy.getRainProbabilityThresholdPercent() < 0 || policy.getRainProbabilityThresholdPercent() > 100))
                || (policy.getRainPrecipitationThresholdMm() != null
                && policy.getRainPrecipitationThresholdMm().signum() < 0)) {
            return insufficient("Les paramètres de fraîcheur ou de seuil météo sont invalides.");
        }
        if (rainfallRuleConfigured && !isFreshForecast(facts, policy, now)) {
            return insufficient("La prévision météo nécessaire à la règle de pluie est indisponible ou trop ancienne.");
        }

        boolean needed = facts.soilMoisturePercent().compareTo(policy.getSoilMoistureThresholdPercent()) < 0;
        String weatherContext = weatherContext(facts);
        if (!needed) {
            return new Decision(true, false, null, null,
                    "L'humidité mesurée (" + facts.soilMoisturePercent()
                            + " %) est au moins égale au seuil configuré ("
                            + policy.getSoilMoistureThresholdPercent() + " %)." + weatherContext,
                    RecommendationStatus.READY);
        }

        if (rainfallRuleConfigured
                && facts.forecastPrecipitationProbabilityPercent() >= policy.getRainProbabilityThresholdPercent()
                && facts.forecastPrecipitationAmountMm().compareTo(policy.getRainPrecipitationThresholdMm()) >= 0) {
            return new Decision(true, false, null, null,
                    "L'humidité est sous le seuil, mais la prévision annonce une pluie atteignant les seuils configurés ; irrigation différée." + weatherContext,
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
                return insufficient("Le volume indicatif ne peut pas être proposé sans mesure du réservoir associé à cette ferme.");
            }
            if (policy.getMaximumWaterMeasurementAge() == null
                    || policy.getMaximumWaterMeasurementAge().isNegative()) {
                return insufficient("La durée maximale de validité de la mesure d'eau est mal configurée.");
            }
            if (facts.waterMeasuredAt().isAfter(now)
                    || facts.waterMeasuredAt().plus(policy.getMaximumWaterMeasurementAge()).isBefore(now)) {
                return insufficient("La mesure du réservoir est trop ancienne ou datée dans le futur.");
            }
            if (facts.availableWaterLiters() < volumeLiters) {
                return insufficient("Le volume calculé dépasse l'eau disponible hors réserve de sécurité dans le réservoir associé.");
            }
        }
        String suggestion = volumeLiters == null
                ? " Le volume et la durée restent non calculés tant que les paramètres hydriques validés ne sont pas configurés."
                : " Volume indicatif : " + volumeLiters + " L."
                + (durationMinutes == null ? " La durée reste non calculée faute de débit validé."
                : " Durée indicative : " + durationMinutes + " min.");
        return new Decision(true, true, durationMinutes, volumeLiters,
                "L'humidité mesurée (" + facts.soilMoisturePercent()
                        + " %) est inférieure au seuil configuré ("
                        + policy.getSoilMoistureThresholdPercent() + " %). Une irrigation est suggérée, sans démarrage automatique."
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

    private static boolean isPercent(BigDecimal value) {
        return value != null && value.signum() >= 0 && value.compareTo(new BigDecimal("100")) <= 0;
    }

    private static String weatherContext(RecommendationDataSnapshot facts) {
        String weather = facts.weatherAvailable()
                ? " Prévision utilisée : " + facts.weatherSummary() + "."
                : " Aucune prévision météo exploitable n'a été récupérée.";
        return weather + solarContext(facts) + cropContext(facts) + waterContext(facts);
    }

    private static String cropContext(RecommendationDataSnapshot facts) {
        if (facts.cropName() == null) {
            return " Aucune culture active n'est enregistrée sur cette parcelle ; aucun besoin propre à une culture n'est supposé.";
        }
        return " Culture active : " + facts.cropName() + " (" + facts.cropStatus() + ").";
    }

    private static String waterContext(RecommendationDataSnapshot facts) {
        if (facts.waterTankId() == null || facts.availableWaterLiters() == null || facts.waterMeasuredAt() == null) {
            return " Aucune mesure exploitable du réservoir associé n'a été récupérée.";
        }
        return " Réservoir " + facts.waterTankId() + " : " + facts.availableWaterLiters()
                + " L disponibles hors réserve de sécurité, mesurés à " + facts.waterMeasuredAt() + ".";
    }
    private static String solarContext(RecommendationDataSnapshot facts) {
        String status = facts.solarStatus() == null ? "UNAVAILABLE" : facts.solarStatus();
        if ("AVAILABLE".equals(status) && facts.solarCurrentPowerWatts() != null) {
            if (facts.solarCurrentPowerWatts() <= 0) {
                return " Aucune production solaire instantanée n'a été mesurée au moment du calcul ; si la pompe dépend du solaire, privilégier un créneau de production, selon les contraintes agronomiques.";
            }
            return " Production solaire fraîche au moment du calcul : " + facts.solarCurrentPowerWatts()
                    + " W. Cette valeur est un contexte de planification et ne valide pas à elle seule la puissance requise par la pompe.";
        }
        if ("STALE".equals(status)) return " Les relevés solaires sont périmés ; aucune disponibilité actuelle n'en est déduite.";
        if ("PARTIAL".equals(status)) return " Les relevés solaires sont partiels ; la puissance disponible peut être incomplète.";
        if ("NO_DATA".equals(status)) return " Aucune mesure solaire n'est disponible pour cette ferme.";
        return " Le service solaire est indisponible ; la recommandation continue sans donnée énergétique.";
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
