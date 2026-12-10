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
import com.aquasol.dashboard.api.IrrigationOperationSummaryDTO;
import com.aquasol.dashboard.api.ParcelSummaryDTO;
import com.aquasol.dashboard.api.Section;
import com.aquasol.dashboard.api.SolarInstallationSummaryDTO;
import com.aquasol.dashboard.api.SolarSummaryDTO;
import com.aquasol.dashboard.api.WaterSummaryDTO;
import com.aquasol.dashboard.api.WeatherSummaryDTO;
import com.aquasol.dashboard.client.AlertPageDTO;
import com.aquasol.dashboard.client.AlertsClient;
import com.aquasol.dashboard.client.FarmClient;
import com.aquasol.dashboard.client.FarmDTO;
import com.aquasol.dashboard.client.IrrigationClient;
import com.aquasol.dashboard.client.IrrigationHistoryPageDTO;
import com.aquasol.dashboard.client.IrrigationOperationDTO;
import com.aquasol.dashboard.client.ParcelDTO;
import com.aquasol.dashboard.client.ServiceCallException;
import com.aquasol.dashboard.client.SolarClient;
import com.aquasol.dashboard.client.SolarInstallationDTO;
import com.aquasol.dashboard.client.SolarProductionDTO;
import com.aquasol.dashboard.client.WaterAvailabilityDTO;
import com.aquasol.dashboard.client.WaterClient;
import com.aquasol.dashboard.client.WaterLevelDTO;
import com.aquasol.dashboard.client.WeatherClient;
import com.aquasol.dashboard.client.WeatherCurrentDTO;
import com.aquasol.dashboard.common.FarmAccessDeniedException;
import com.aquasol.dashboard.common.FarmServiceUnavailableException;
import com.aquasol.dashboard.common.NoFarmException;
import org.springframework.beans.factory.annotation.Autowired;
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
    private final IrrigationClient irrigationClient;
    private final ExecutorService executor;
    private final Clock clock;
    private final DashboardSettings settings;

    @Autowired
    public DashboardService(FarmClient farmClient, WaterClient waterClient, SolarClient solarClient,
                            WeatherClient weatherClient, AlertsClient alertsClient, IrrigationClient irrigationClient,
                            ExecutorService executor,
                            Clock clock, DashboardSettings settings) {
        this.farmClient = farmClient;
        this.waterClient = waterClient;
        this.solarClient = solarClient;
        this.weatherClient = weatherClient;
        this.alertsClient = alertsClient;
        this.irrigationClient = irrigationClient;
        this.executor = executor;
        this.clock = clock;
        this.settings = settings;
    }

    /** Compatibility constructor for callers that have not yet wired Irrigation Service. */
    public DashboardService(FarmClient farmClient, WaterClient waterClient, SolarClient solarClient,
                            WeatherClient weatherClient, AlertsClient alertsClient, ExecutorService executor,
                            Clock clock, DashboardSettings settings) {
        this(farmClient, waterClient, solarClient, weatherClient, alertsClient, null, executor, clock, settings);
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
        // Eau : d'abord la cuve rattachee a la ferme ; sans cuve rattachee, on garde l'ancien comportement
        // (cuve de la mesure la plus recente, section PARTIAL "TANK_NOT_FARM_SCOPED").
        CompletableFuture<String> farmTankCall = async(() -> waterClient.reservoirs(authorization, farmId))
                .thenApply(DashboardService::firstTank);
        CompletableFuture<Outcome<WaterLevelDTO>> levelCall = farmTankCall.thenCompose(tank ->
                async(() -> tank == null ? waterClient.level(authorization) : waterClient.level(authorization, tank)));
        CompletableFuture<Outcome<WaterAvailabilityDTO>> availabilityCall = farmTankCall.thenCompose(tank ->
                async(() -> tank == null ? waterClient.availability(authorization)
                        : waterClient.availability(authorization, tank)));
        Instant now = clock.instant();
        CompletableFuture<Section<SolarSummaryDTO>> solarCall = solarSectionAsync(authorization, farmId, now);
        CompletableFuture<Outcome<WeatherCurrentDTO>> weatherCall =
                async(() -> weatherClient.current(authorization, farmId));
        CompletableFuture<Outcome<AlertPageDTO>> alertsCall =
                async(() -> alertsClient.recent(authorization, farmId, settings.alertsLimit()));
        CompletableFuture<Section<IrrigationSummaryDTO>> irrigationCall = irrigationSectionAsync(authorization, farmId);
        Section<List<ParcelSummaryDTO>> parcels = parcelsSection(parcelsCall.join());
        Section<WaterSummaryDTO> water = waterSection(levelCall.join(), availabilityCall.join(), now,
                farmTankCall.join() != null);
        Section<SolarSummaryDTO> solar = solarCall.join();
        Section<WeatherSummaryDTO> weather = weatherSection(weatherCall.join(), now);
        Section<IrrigationSummaryDTO> irrigation = irrigationCall.join();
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
        List<ParcelSummaryDTO> parcels = outcome.value().stream().filter(Objects::nonNull)
                .map(p -> new ParcelSummaryDTO(p.id(), p.name(), p.areaHectares()))
                .toList();
        return Section.available(parcels, null);
    }

    private static String firstTank(Outcome<java.util.List<com.aquasol.dashboard.client.WaterReservoirDTO>> outcome) {
        if (outcome == null || !outcome.ok() || outcome.value() == null) return null;
        return outcome.value().stream().filter(Objects::nonNull)
                .map(com.aquasol.dashboard.client.WaterReservoirDTO::tankId)
                .filter(tank -> tank != null && !tank.isBlank())
                .sorted().findFirst().orElse(null);
    }

    private Section<WaterSummaryDTO> waterSection(Outcome<WaterLevelDTO> level,
                                                  Outcome<WaterAvailabilityDTO> availability, Instant now,
                                                  boolean farmScoped) {
        if (!level.ok() || level.value() == null) {
            return failure(level);
        }
        WaterLevelDTO l = level.value();
        WaterAvailabilityDTO a = availability.ok() ? availability.value() : null;
        WaterSummaryDTO data = new WaterSummaryDTO(l.tankId(), l.levelPercent(), l.levelLiters(),
                l.capacityLiters(), l.criticalLevelPercent(), l.belowCriticalLevel(),
                a == null ? null : a.availableLiters(), a == null ? null : a.consumptionLitersPerHour());
        Instant asOf = oldest(l.timestamp(), a == null ? null : a.timestamp());
        String scope = farmScoped ? "" : "_AND_TANK_NOT_FARM_SCOPED";
        if (a == null) {
            String reason = availability.kind() == Outcome.Kind.NOT_FOUND || availability.ok()
                    ? "AVAILABILITY_NO_DATA" + scope
                    : "AVAILABILITY_" + availability.kind().name() + scope;
            return Section.partial(data, asOf, reason);
        }
        if (isStale(asOf, now, settings.staleWaterMinutes())) {
            return Section.stale(data, asOf, "OLDER_THAN_" + settings.staleWaterMinutes() + "_MINUTES" + scope);
        }
        // Cuve rattachee a la ferme : la donnee est complete.
        return farmScoped ? Section.available(data, asOf) : Section.partial(data, asOf, "TANK_NOT_FARM_SCOPED");
    }

    private CompletableFuture<Section<SolarSummaryDTO>> solarSectionAsync(String authorization, long farmId,
                                                                           Instant now) {
        CompletableFuture<Outcome<List<SolarInstallationDTO>>> installationsCall =
                async(() -> solarClient.installations(authorization));
        CompletableFuture<Section<SolarSummaryDTO>> result = installationsCall.thenCompose(outcome -> {
            if (!outcome.ok() || outcome.value() == null) {
                return CompletableFuture.completedFuture(failure(outcome));
            }
            List<SolarInstallationDTO> farmInstallations = outcome.value().stream()
                    .filter(i -> i != null && i.installationId() != null && i.farmId() != null
                            && i.farmId() == farmId)
                    .toList();
            if (farmInstallations.isEmpty()) {
                return CompletableFuture.completedFuture(Section.noData("NO_INSTALLATION_FOR_FARM"));
            }
            List<CompletableFuture<Outcome<SolarProductionDTO>>> productionCalls = farmInstallations.stream()
                    .map(i -> async(() -> solarClient.production(authorization, i.installationId())))
                    .toList();
            CompletableFuture<?>[] futures = productionCalls.toArray(CompletableFuture[]::new);
            return CompletableFuture.allOf(futures)
                    .thenApply(ignored -> solarSection(farmInstallations, productionCalls, now));
        });
        return result.completeOnTimeout(Section.unavailable("TIMEOUT"), settings.sectionTimeoutMs(),
                TimeUnit.MILLISECONDS);
    }

    private Section<SolarSummaryDTO> solarSection(List<SolarInstallationDTO> installations,
                                                   List<CompletableFuture<Outcome<SolarProductionDTO>>> calls,
                                                   Instant now) {
        List<Outcome<SolarProductionDTO>> outcomes = calls.stream().map(CompletableFuture::join).toList();
        List<SolarInstallationSummaryDTO> details = new java.util.ArrayList<>();
        List<SolarProductionDTO> measurements = new java.util.ArrayList<>();
        boolean missing = false;
        for (int i = 0; i < outcomes.size(); i++) {
            Outcome<SolarProductionDTO> outcome = outcomes.get(i);
            SolarInstallationDTO installation = installations.get(i);
            if (!outcome.ok() || outcome.value() == null) {
                missing = true;
                DataStatus status = outcome.kind() == Outcome.Kind.NOT_FOUND ? DataStatus.NO_DATA : DataStatus.UNAVAILABLE;
                details.add(new SolarInstallationSummaryDTO(installation.installationId(), null, null, null,
                        null, null, status, outcome.kind().name()));
                continue;
            }
            SolarProductionDTO p = outcome.value();
            measurements.add(p);
            boolean noMeasurement = p.currentPower() == null && p.energyProduced() == null;
            boolean incompleteMeasurement = p.currentPower() == null || p.energyProduced() == null;
            if (incompleteMeasurement) missing = true;
            DataStatus status = noMeasurement ? DataStatus.NO_DATA : incompleteMeasurement ? DataStatus.PARTIAL
                    : isStale(p.measuredAt(), now, settings.staleSolarMinutes()) ? DataStatus.STALE : DataStatus.AVAILABLE;
            details.add(new SolarInstallationSummaryDTO(p.installationId(), p.currentPower(), p.powerUnit(),
                    p.energyProduced(), p.energyUnit(), p.measuredAt(), status,
                    noMeasurement ? "NO_MEASUREMENT" : incompleteMeasurement ? "INCOMPLETE_MEASUREMENTS"
                            : status == DataStatus.STALE
                                    ? "OLDER_THAN_" + settings.staleSolarMinutes() + "_MINUTES" : null));
        }
        boolean hasAnyMeasurement = measurements.stream()
                .anyMatch(p -> p.currentPower() != null || p.energyProduced() != null);
        if (!hasAnyMeasurement) {
            Outcome<SolarProductionDTO> failed = outcomes.stream().filter(o -> !o.ok()).findFirst().orElse(null);
            if (failed != null && failed.kind() != Outcome.Kind.NOT_FOUND) return failure(failed);
            return Section.noData("NO_MEASUREMENT");
        }

        boolean allPower = outcomes.stream().allMatch(o -> o.ok() && o.value() != null && o.value().currentPower() != null);
        boolean allEnergyValues = outcomes.stream()
                .allMatch(o -> o.ok() && o.value() != null && o.value().energyProduced() != null);
        boolean energyAligned = allEnergyValues
                && measurements.stream().allMatch(p -> p.measuredAt() != null)
                && measurements.stream().map(SolarProductionDTO::measuredAt).distinct().count() == 1;
        boolean energyNotAligned = allEnergyValues && !energyAligned;
        boolean allEnergy = allEnergyValues && energyAligned;
        Double totalPower = allPower ? measurements.stream().mapToDouble(SolarProductionDTO::currentPower).sum() : null;
        Double totalEnergy = allEnergy ? measurements.stream().mapToDouble(SolarProductionDTO::energyProduced).sum() : null;
        Instant asOf = measurements.stream().map(SolarProductionDTO::measuredAt).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(null);
        SolarSummaryDTO data = new SolarSummaryDTO(installations.size(), totalPower,
                measurements.stream().map(SolarProductionDTO::powerUnit).filter(Objects::nonNull).findFirst().orElse(null),
                totalEnergy,
                measurements.stream().map(SolarProductionDTO::energyUnit).filter(Objects::nonNull).findFirst().orElse(null),
                asOf, details);
        if (missing || energyNotAligned) {
            String reason = energyNotAligned ? "ENERGY_INTERVALS_NOT_ALIGNED"
                    : "SOME_INSTALLATIONS_HAVE_INCOMPLETE_DATA";
            return Section.partial(data, asOf, reason);
        }
        return withFreshness(data, asOf, now, settings.staleSolarMinutes());
    }

    private CompletableFuture<Section<IrrigationSummaryDTO>> irrigationSectionAsync(String authorization, long farmId) {
        if (irrigationClient == null) {
            return CompletableFuture.completedFuture(Section.unavailable("SERVICE_NOT_DEPLOYED"));
        }
        CompletableFuture<Outcome<IrrigationHistoryPageDTO>> recent =
                async(() -> irrigationClient.recent(authorization, farmId, 0, 5));
        CompletableFuture<Outcome<IrrigationHistoryPageDTO>> running =
                async(() -> irrigationClient.history(authorization, farmId, "RUNNING", 0, 1));
        CompletableFuture<Outcome<IrrigationHistoryPageDTO>> scheduled =
                async(() -> irrigationClient.history(authorization, farmId, "SCHEDULED", 0, 1));
        CompletableFuture<Section<IrrigationSummaryDTO>> result = CompletableFuture.allOf(recent, running, scheduled)
                .thenApply(ignored -> irrigationSection(recent.join(), running.join(), scheduled.join()));
        return result.completeOnTimeout(Section.unavailable("TIMEOUT"), settings.sectionTimeoutMs(),
                TimeUnit.MILLISECONDS);
    }

    private Section<IrrigationSummaryDTO> irrigationSection(Outcome<IrrigationHistoryPageDTO> recent,
                                                              Outcome<IrrigationHistoryPageDTO> running,
                                                              Outcome<IrrigationHistoryPageDTO> scheduled) {
        boolean hasRecent = recent.ok() && recent.value() != null;
        boolean hasRunning = running.ok() && running.value() != null;
        boolean hasScheduled = scheduled.ok() && scheduled.value() != null;
        if (!hasRecent && !hasRunning && !hasScheduled) {
            if (recent.kind() == Outcome.Kind.NOT_FOUND && running.kind() == Outcome.Kind.NOT_FOUND
                    && scheduled.kind() == Outcome.Kind.NOT_FOUND) {
                return Section.unavailable("SERVICE_NOT_DEPLOYED");
            }
            Outcome<?> failed = List.of(recent, running, scheduled).stream().filter(o -> !o.ok()).findFirst()
                    .orElse(Outcome.timeout());
            return failure(failed);
        }
        List<IrrigationOperationSummaryDTO> operations = hasRecent && recent.value().operations() != null
                ? recent.value().operations().stream().filter(Objects::nonNull).map(this::irrigationOperation).toList()
                : null;
        IrrigationSummaryDTO data = new IrrigationSummaryDTO(
                hasRunning ? running.value().totalElements() : null,
                hasScheduled ? scheduled.value().totalElements() : null,
                operations);
        boolean partial = !hasRecent || !hasRunning || !hasScheduled
                || (hasRecent && recent.value().operations() == null);
        if (partial) return Section.partial(data, null, "ONE_OR_MORE_IRRIGATION_INDICATORS_UNAVAILABLE");
        return Section.available(data, null);
    }

    private IrrigationOperationSummaryDTO irrigationOperation(IrrigationOperationDTO operation) {
        return new IrrigationOperationSummaryDTO(operation.irrigationId(), operation.scheduleId(), operation.parcelId(),
                operation.pumpId(), operation.operationType(), operation.status(), operation.scheduledAt(),
                operation.startedAt(), operation.stoppedAt(), operation.durationMinutes(),
                operation.plannedDurationMinutes(), operation.waterVolume());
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
        if (page == null || page.items() == null) {
            return Section.noData("NO_DATA_FROM_SERVICE");
        }
        List<AlertSummaryDTO> alerts = page.items().stream()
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
        if (isStale(asOf, now, staleAfterMinutes)) {
            return Section.stale(data, asOf, "OLDER_THAN_" + staleAfterMinutes + "_MINUTES");
        }
        return Section.available(data, asOf);
    }

    private static boolean isStale(Instant asOf, Instant now, int staleAfterMinutes) {
        return asOf != null && Duration.between(asOf, now).compareTo(Duration.ofMinutes(staleAfterMinutes)) > 0;
    }

    private static Instant oldest(Instant first, Instant second) {
        if (first == null) return second;
        if (second == null) return first;
        return first.isBefore(second) ? first : second;
    }
}
