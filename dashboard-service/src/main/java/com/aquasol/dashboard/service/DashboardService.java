package com.aquasol.dashboard.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.aquasol.dashboard.api.AlertSummaryDTO;
import com.aquasol.dashboard.api.DashboardResponseDTO;
import com.aquasol.dashboard.api.DataStatus;
import com.aquasol.dashboard.api.FarmSummaryDTO;
import com.aquasol.dashboard.api.IrrigationSummaryDTO;
import com.aquasol.dashboard.api.ParcelSummaryDTO;
import com.aquasol.dashboard.api.Section;
import com.aquasol.dashboard.api.SolarSummaryDTO;
import com.aquasol.dashboard.api.WaterSummaryDTO;
import com.aquasol.dashboard.api.WeatherSummaryDTO;
import com.aquasol.dashboard.client.AlertPageDTO;
import com.aquasol.dashboard.client.AlertsClient;
import com.aquasol.dashboard.client.FarmClient;
import com.aquasol.dashboard.client.FarmDTO;
import com.aquasol.dashboard.client.ParcelDTO;
import com.aquasol.dashboard.client.ServiceCallException;
import com.aquasol.dashboard.client.SolarClient;
import com.aquasol.dashboard.client.SolarProductionDTO;
import com.aquasol.dashboard.client.WaterAvailabilityDTO;
import com.aquasol.dashboard.client.WaterClient;
import com.aquasol.dashboard.client.WaterLevelDTO;
import com.aquasol.dashboard.client.WeatherClient;
import com.aquasol.dashboard.client.WeatherCurrentDTO;
import com.aquasol.dashboard.common.FarmAccessDeniedException;
import com.aquasol.dashboard.common.FarmServiceUnavailableException;
import com.aquasol.dashboard.common.NoFarmException;
import org.springframework.stereotype.Service;

/**
 * Agregation des donnees de l exploitation (Dashboard BFF). Aucune logique metier, aucune base de donnees :
 * on interroge les API des autres services avec le JWT de l utilisateur et on assemble une reponse unique.
 *
 * Principes :
 * - l exploitation vient du Farm Service (celles de l utilisateur), jamais d un farmId libre ;
 * - les autres appels partent EN PARALLELE, chacun avec son delai : le tableau de bord reste rapide ;
 * - un echec devient une section UNAVAILABLE / NO_DATA, jamais une valeur inventee ;
 * - une donnee trop ancienne est renvoyee avec le statut STALE et sa date.
 */
@Service
public class DashboardService {

    private final FarmClient farmClient;
    private final WaterClient waterClient;
    private final SolarClient solarClient;
    private final WeatherClient weatherClient;
    private final AlertsClient alertsClient;
    private final ExecutorService executor;
    private final Clock clock;
    private final DashboardSettings settings;

    public DashboardService(FarmClient farmClient, WaterClient waterClient, SolarClient solarClient,
                            WeatherClient weatherClient, AlertsClient alertsClient, ExecutorService executor,
                            Clock clock, DashboardSettings settings) {
        this.farmClient = farmClient;
        this.waterClient = waterClient;
        this.solarClient = solarClient;
        this.weatherClient = weatherClient;
        this.alertsClient = alertsClient;
        this.executor = executor;
        this.clock = clock;
        this.settings = settings;
    }

    /**
     * @throws FarmServiceUnavailableException le Farm Service ne repond pas (503)
     * @throws NoFarmException                 l utilisateur n a aucune exploitation (404)
     * @throws FarmAccessDeniedException       farmId n est pas une exploitation de l utilisateur (403)
     */
    public DashboardResponseDTO build(String authorization, Long requestedFarmId) {
        FarmDTO farm = selectFarm(authorization, requestedFarmId);
        long farmId = farm.id();

        // Tous les appels partent en meme temps (une seule attente, pas une somme d attentes).
        CompletableFuture<Outcome<List<ParcelDTO>>> parcelsCall = async(() -> farmClient.parcels(authorization, farmId));
        CompletableFuture<Outcome<WaterLevelDTO>> levelCall = async(() -> waterClient.level(authorization));
        CompletableFuture<Outcome<WaterAvailabilityDTO>> availabilityCall =
                async(() -> waterClient.availability(authorization));
        CompletableFuture<Outcome<SolarProductionDTO>> solarCall = settings.solarInstallationId().isBlank()
                ? null
                : async(() -> solarClient.production(authorization, settings.solarInstallationId()));
        CompletableFuture<Outcome<WeatherCurrentDTO>> weatherCall =
                async(() -> weatherClient.current(authorization, farmId));
        CompletableFuture<Outcome<AlertPageDTO>> alertsCall =
                async(() -> alertsClient.recent(authorization, settings.alertsLimit()));

        Instant now = clock.instant();
        Section<List<ParcelSummaryDTO>> parcels = parcelsSection(parcelsCall.join());
        Section<WaterSummaryDTO> water = waterSection(levelCall.join(), availabilityCall.join(), now);
        Section<SolarSummaryDTO> solar = solarCall == null
                ? Section.unavailable("NOT_CONFIGURED")
                : solarSection(solarCall.join(), now);
        Section<WeatherSummaryDTO> weather = weatherSection(weatherCall.join(), now);
        // Le service d irrigation n existe pas encore dans develop : on le dit, on n invente rien.
        Section<IrrigationSummaryDTO> irrigation = Section.unavailable("SERVICE_NOT_DEPLOYED");
        Section<List<AlertSummaryDTO>> alerts = alertsSection(alertsCall.join());

        FarmSummaryDTO farmSummary = new FarmSummaryDTO(farm.id(), farm.name(), farm.location(),
                farm.areaHectares(), parcels);

        Map<String, DataStatus> availability = new LinkedHashMap<>();
        availability.put("parcels", parcels.status());
        availability.put("waterSummary", water.status());
        availability.put("solarSummary", solar.status());
        availability.put("weatherSummary", weather.status());
        availability.put("irrigationSummary", irrigation.status());
        availability.put("recentAlerts", alerts.status());

        return new DashboardResponseDTO(now, farmSummary, water, solar, weather, irrigation, alerts, availability);
    }

    // ---------------------------------------------------------------- exploitation

    private FarmDTO selectFarm(String authorization, Long requestedFarmId) {
        List<FarmDTO> farms;
        try {
            farms = farmClient.farms(authorization).stream().filter(f -> f.id() != null).toList();
        } catch (ServiceCallException e) {
            throw new FarmServiceUnavailableException(e.status());
        }
        if (farms.isEmpty()) {
            throw new NoFarmException();
        }
        if (requestedFarmId != null) {
            return farms.stream()
                    .filter(f -> requestedFarmId.equals(f.id()))
                    .findFirst()
                    .orElseThrow(FarmAccessDeniedException::new);
        }
        return farms.stream().min(Comparator.comparing(FarmDTO::id)).orElseThrow(NoFarmException::new);
    }

    // ---------------------------------------------------------------- appels en parallele

    private <T> CompletableFuture<Outcome<T>> async(Supplier<T> call) {
        return CompletableFuture.supplyAsync(() -> Outcome.of(call), executor)
                .completeOnTimeout(Outcome.timeout(), settings.sectionTimeoutMs(), TimeUnit.MILLISECONDS);
    }

    // ---------------------------------------------------------------- sections

    private Section<List<ParcelSummaryDTO>> parcelsSection(Outcome<List<ParcelDTO>> outcome) {
        if (!outcome.ok() || outcome.value() == null) {
            return failure(outcome);
        }
        List<ParcelSummaryDTO> parcels = outcome.value().stream()
                .map(p -> new ParcelSummaryDTO(p.id(), p.name(), p.areaHectares()))
                .toList();
        return Section.available(parcels, null);
    }

    private Section<WaterSummaryDTO> waterSection(Outcome<WaterLevelDTO> level,
                                                  Outcome<WaterAvailabilityDTO> availability, Instant now) {
        if (!level.ok() || level.value() == null) {
            return failure(level);
        }
        WaterLevelDTO l = level.value();
        // La disponibilite est un complement : si elle manque, on garde le niveau.
        WaterAvailabilityDTO a = availability.ok() ? availability.value() : null;
        WaterSummaryDTO data = new WaterSummaryDTO(l.tankId(), l.levelPercent(), l.levelLiters(),
                l.capacityLiters(), l.criticalLevelPercent(), l.belowCriticalLevel(),
                a == null ? null : a.availableLiters(), a == null ? null : a.consumptionLitersPerHour());
        return withFreshness(data, l.timestamp(), now, settings.staleWaterMinutes());
    }

    private Section<SolarSummaryDTO> solarSection(Outcome<SolarProductionDTO> outcome, Instant now) {
        if (!outcome.ok() || outcome.value() == null) {
            return failure(outcome);
        }
        SolarProductionDTO p = outcome.value();
        if (p.currentPower() == null && p.energyProduced() == null) {
            return Section.noData("NO_MEASUREMENT");
        }
        SolarSummaryDTO data = new SolarSummaryDTO(p.installationId(), p.currentPower(), p.powerUnit(),
                p.energyProduced(), p.energyUnit(), p.measuredAt());
        return withFreshness(data, p.measuredAt(), now, settings.staleSolarMinutes());
    }

    private Section<WeatherSummaryDTO> weatherSection(Outcome<WeatherCurrentDTO> outcome, Instant now) {
        if (!outcome.ok() || outcome.value() == null) {
            return failure(outcome);
        }
        WeatherCurrentDTO w = outcome.value();
        WeatherSummaryDTO data = new WeatherSummaryDTO(w.location(), w.temperature(), w.humidity(), w.windSpeed(),
                w.precipitation(), w.weatherCondition(), w.observedAt(), w.source());
        return withFreshness(data, w.observedAt(), now, settings.staleWeatherMinutes());
    }

    /** Aucune alerte est un etat valide (AVAILABLE avec une liste vide), pas une absence de donnee. */
    private Section<List<AlertSummaryDTO>> alertsSection(Outcome<AlertPageDTO> outcome) {
        if (!outcome.ok()) {
            return failure(outcome);
        }
        AlertPageDTO page = outcome.value();
        List<AlertSummaryDTO> alerts = page == null || page.items() == null
                ? List.of()
                : page.items().stream()
                        .filter(Objects::nonNull)
                        .map(a -> new AlertSummaryDTO(a.id(), a.alertType(), a.severity(), a.message(),
                                a.createdAt(), a.status()))
                        .toList();
        return Section.available(alerts, null);
    }

    // ---------------------------------------------------------------- statuts

    private static <T> Section<T> failure(Outcome<?> outcome) {
        if (outcome.kind() == Outcome.Kind.NOT_FOUND || outcome.kind() == Outcome.Kind.OK) {
            // 404 du service, ou reponse vide : il n y a pas de donnee (et on ne l invente pas)
            return Section.noData("NO_DATA_FROM_SERVICE");
        }
        return Section.unavailable(outcome.kind().name());
    }

    private static <T> Section<T> withFreshness(T data, Instant asOf, Instant now, int staleAfterMinutes) {
        if (asOf != null && Duration.between(asOf, now).compareTo(Duration.ofMinutes(staleAfterMinutes)) > 0) {
            return Section.stale(data, asOf, "OLDER_THAN_" + staleAfterMinutes + "_MINUTES");
        }
        return Section.available(data, asOf);
    }
}
