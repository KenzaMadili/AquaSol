package com.aquasol.irrigation.recommendation.service;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import com.aquasol.irrigation.dto.ScheduleIrrigationRequestDTO;
import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.entity.IrrigationSchedule;
import com.aquasol.irrigation.recommendation.dto.*;
import com.aquasol.irrigation.recommendation.engine.RecommendationEngine;
import com.aquasol.irrigation.recommendation.entity.IrrigationRecommendation;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;
import com.aquasol.irrigation.recommendation.repository.RecommendationRepository;
import com.aquasol.irrigation.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class RecommendationService {
    private final RecommendationRepository repository;
    private final FarmServiceClient farmClient;
    private final SimulationServiceClient simulationClient;
    private final WeatherServiceClient weatherClient;
    private final RecommendationEngine engine;
    private final RecommendationPolicyProperties policy;
    private final IrrigationService irrigationService;
    private final IrrigationScheduleService scheduleService;
    private final WaterServiceClient waterClient;
    private final Clock clock;

    public RecommendationService(
            RecommendationRepository repository,
            FarmServiceClient farmClient,
            SimulationServiceClient simulationClient,
            WeatherServiceClient weatherClient,
            RecommendationEngine engine,
            RecommendationPolicyProperties policy,
            IrrigationService irrigationService,
            IrrigationScheduleService scheduleService,
            WaterServiceClient waterClient,
            Clock clock) {
        this.repository = repository;
        this.farmClient = farmClient;
        this.simulationClient = simulationClient;
        this.weatherClient = weatherClient;
        this.engine = engine;
        this.policy = policy;
        this.irrigationService = irrigationService;
        this.scheduleService = scheduleService;
        this.waterClient = waterClient;
        this.clock = clock;
    }

    public RecommendationResponse generate(GenerateRecommendationRequest request, Long userId, String authorization) {
        Instant now = Instant.now(clock);
        FarmServiceClient.ParcelInfo parcel = farmClient.findOwnedParcel(request.parcelId(), authorization);
        if (parcel == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable ou inaccessible.");

        SimulationServiceClient.SoilMoistureInfo soil = null;
        try {
            soil = simulationClient.getSoilMoisture(parcel.id());
            if (soil != null && !parcel.id().equals(soil.parcelId())) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Le service de sol a renvoyé une mesure pour une autre parcelle.");
            }
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode().value() != 404) throw exception;
        }

        WeatherSnapshot weather = weatherClient.getForecast(parcel.farmId(), authorization)
                .map(forecast -> forecast.forecastItems().stream()
                        .filter(item -> item.forecastDateTime() != null && !item.forecastDateTime().isBefore(now))
                        .min(Comparator.comparing(WeatherServiceClient.ForecastItem::forecastDateTime))
                        .map(item -> new WeatherSnapshot(
                                forecast.retrievedAt(), item.precipitationProbability(),
                                item.precipitationAmountAsBigDecimal(), describe(item)))
                        .orElse(new WeatherSnapshot(forecast.retrievedAt(), null, null, "Aucune échéance météo disponible")))
                .orElse(null);

        boolean soilValueAvailable = soil != null && Double.isFinite(soil.moisturePercent());
        RecommendationDataSnapshot snapshot = new RecommendationDataSnapshot(
                parcel.farmId(), parcel.id(), parcel.name(), parcel.areaHectares(),
                soilValueAvailable ? BigDecimal.valueOf(soil.moisturePercent()) : null,
                soil == null ? null : soil.generatedAt(),
                weather == null ? null : weather.summary(),
                weather == null ? null : weather.rainProbability(),
                weather == null ? null : weather.precipitationMm(),
                weather == null ? null : weather.retrievedAt(),
                soilValueAvailable, weather != null && weather.rainProbability() != null && weather.precipitationMm() != null);

        RecommendationEngine.Decision decision = engine.evaluate(snapshot, policy, now);
        IrrigationRecommendation recommendation = repository.save(
                new IrrigationRecommendation(userId, snapshot, decision, now));
        return RecommendationResponse.from(recommendation);
    }

    public RecommendationResponse getDetails(Long recommendationId, Long userId, String authorization) {
        IrrigationRecommendation recommendation = findOwned(recommendationId, userId);
        farmClient.verifyParcelOwnership(recommendation.getFarmId(), recommendation.getParcelId(), authorization);
        return RecommendationResponse.from(recommendation);
    }

    public List<RecommendationResponse> list(Long parcelId, Long userId, String authorization) {
        if (parcelId != null && farmClient.findOwnedParcel(parcelId, authorization) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable ou inaccessible.");
        }
        List<IrrigationRecommendation> recommendations = parcelId == null
                ? repository.findByUserIdOrderByGeneratedAtDesc(userId)
                : repository.findByUserIdAndParcelIdOrderByGeneratedAtDesc(userId, parcelId);
        return recommendations.stream()
                .filter(recommendation -> isStillOwned(recommendation, authorization))
                .map(RecommendationResponse::from).toList();
    }

    @Transactional
    public ApplyRecommendationResponse apply(
            Long recommendationId, ApplyRecommendationRequest request, Long userId, String authorization) {
        if (request == null || !Boolean.TRUE.equals(request.confirmation())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Une confirmation explicite est obligatoire.");
        }
        if (request.executionMode() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "executionMode est obligatoire.");
        }
        IrrigationRecommendation recommendation = repository.findByIdAndUserIdForUpdate(recommendationId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recommandation introuvable."));
        farmClient.verifyParcelOwnership(recommendation.getFarmId(), recommendation.getParcelId(), authorization);
        if (!recommendation.isIrrigationNeeded()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette recommandation ne demande pas d'irrigation.");
        }
        if (recommendation.getStatus() != RecommendationStatus.READY) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette recommandation n'est plus applicable.");
        }
        Integer duration = recommendation.getSuggestedDurationMinutes();
        if (duration == null || duration <= 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Aucune durée validée n'est disponible pour appliquer cette recommandation.");
        }
        Optional<WaterServiceClient.WaterAvailabilityInfo> water = waterClient.getAvailability(authorization);
        if (water.isPresent()) {
            WaterServiceClient.WaterAvailabilityInfo availability = water.get();
            Instant now = Instant.now(clock);
            if (availability.timestamp() == null || availability.timestamp().isAfter(now)
                    || availability.timestamp().plus(policy.getMaximumWaterMeasurementAge()).isBefore(now)) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "La mesure d'eau est absente ou trop ancienne pour vérifier cette action.");
            }
            if (recommendation.getSuggestedWaterVolumeLiters() != null
                    && availability.availableLiters() < recommendation.getSuggestedWaterVolumeLiters()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Le volume d'eau disponible est inférieur au volume recommandé.");
            }
        }

        Long irrigationId = null;
        Long scheduleId = null;
        if (request.executionMode() == ExecutionMode.IMMEDIATE) {
            if (request.scheduledAt() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scheduledAt ne s'applique qu'au mode SCHEDULED.");
            }
            Irrigation irrigation = irrigationService.startIrrigation(
                    recommendation.getFarmId(), recommendation.getParcelId(), userId, authorization, duration);
            irrigationId = irrigation.getId();
        } else if (request.executionMode() == ExecutionMode.SCHEDULED) {
            if (request.scheduledAt() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scheduledAt est obligatoire pour le mode SCHEDULED.");
            }
            IrrigationSchedule schedule = scheduleService.createSchedule(
                    new ScheduleIrrigationRequestDTO(recommendation.getFarmId(), recommendation.getParcelId(), request.scheduledAt(), duration),
                    userId, authorization);
            scheduleId = schedule.getId();
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "executionMode invalide.");
        }

        Instant appliedAt = Instant.now(clock);
        recommendation.markApplied(request.executionMode().name(), irrigationId, scheduleId, appliedAt);
        repository.save(recommendation);
        return new ApplyRecommendationResponse(recommendationId, irrigationId, scheduleId,
                recommendation.getStatus(), appliedAt, request.executionMode(),
                request.executionMode() == ExecutionMode.IMMEDIATE
                        ? "Irrigation démarrée après confirmation ; l'arrêt est prévu après la durée indiquée."
                        : "Irrigation programmée après confirmation."
                + (water.isEmpty() ? " Disponibilité d'eau non vérifiée : Water Service indisponible ou sans mesure." : ""));
    }

    private IrrigationRecommendation findOwned(Long id, Long userId) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recommandation introuvable."));
    }

    private boolean isStillOwned(IrrigationRecommendation recommendation, String authorization) {
        try {
            farmClient.verifyParcelOwnership(recommendation.getFarmId(), recommendation.getParcelId(), authorization);
            return true;
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode().value() == 404) return false;
            throw exception;
        }
    }

    private static String describe(WeatherServiceClient.ForecastItem item) {
        return "à " + item.forecastDateTime() + " : " + item.weatherCondition()
                + ", probabilité de pluie " + item.precipitationProbability()
                + " %, précipitations " + item.precipitationAmount() + " mm";
    }

    private record WeatherSnapshot(Instant retrievedAt, Integer rainProbability, BigDecimal precipitationMm, String summary) {}
}
