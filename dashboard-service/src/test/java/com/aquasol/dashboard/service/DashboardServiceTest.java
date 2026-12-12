package com.aquasol.dashboard.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.aquasol.dashboard.api.DashboardResponseDTO;
import com.aquasol.dashboard.api.DataStatus;
import com.aquasol.dashboard.client.AlertItemDTO;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    private static final String AUTH = "Bearer user-jwt";
    private static final Instant NOW = Instant.parse("2026-11-21T10:00:00Z");
    private static final Instant RECENT = NOW.minusSeconds(60);

    @Mock
    private FarmClient farmClient;
    @Mock
    private WaterClient waterClient;
    @Mock
    private SolarClient solarClient;
    @Mock
    private WeatherClient weatherClient;
    @Mock
    private AlertsClient alertsClient;
    @Mock
    private IrrigationClient irrigationClient;

    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        executor = Executors.newFixedThreadPool(8);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    private DashboardService service(String solarInstallationId, int sectionTimeoutMs) {
        DashboardSettings settings = new DashboardSettings(sectionTimeoutMs, 15, 15, 120, solarInstallationId, 5);
        return new DashboardService(farmClient, waterClient, solarClient, weatherClient, alertsClient,
                irrigationClient, executor, Clock.fixed(NOW, ZoneOffset.UTC), settings);
    }

    private DashboardService service() {
        return service("solar-system-1", 2000);
    }

    // ---------------------------------------------------------------- donnees de test

    private static FarmDTO farm(long id) {
        return new FarmDTO(id, "Ferme " + id, "Marrakech", new BigDecimal("12.5"));
    }

    private static WaterLevelDTO level(Instant at) {
        return new WaterLevelDTO("tank-1", at, 1000.0, 425.0, 42.5, 20.0, false);
    }

    private static WaterAvailabilityDTO availability(Instant at) {
        return new WaterAvailabilityDTO("tank-1", at, 380.0, 30.0, 700.0);
    }

    private static SolarProductionDTO production(Instant at) {
        return new SolarProductionDTO("solar-system-1", 1250.0, 104.2, "W", "Wh", at);
    }

    private static WeatherCurrentDTO weather(Instant at) {
        return new WeatherCurrentDTO(5L, "Marrakech, Morocco", 25.0, 40, 12.0, 0.0, "Sunny", at, "WeatherAPI.com");
    }

    private static AlertPageDTO alerts(AlertItemDTO... items) {
        return new AlertPageDTO(List.of(items), items.length);
    }

    private static IrrigationHistoryPageDTO irrigationHistory(long total, IrrigationOperationDTO... operations) {
        return new IrrigationHistoryPageDTO(5L, null, List.of(operations), total, 0,
                operations.length == 0 ? 1 : operations.length, total == 0 ? 0 : 1);
    }

    private void stubAllHealthy() {
        when(farmClient.farms(AUTH)).thenReturn(List.of(farm(5)));
        when(farmClient.parcels(AUTH, 5)).thenReturn(List.of(new ParcelDTO(1L, "Parcelle 1", new BigDecimal("3.2"))));
        org.mockito.Mockito.lenient().when(waterClient.level(AUTH)).thenReturn(level(RECENT));
        org.mockito.Mockito.lenient().when(waterClient.availability(AUTH)).thenReturn(availability(RECENT));
        when(solarClient.installations(AUTH)).thenReturn(List.of(new SolarInstallationDTO("solar-system-1", 5L, RECENT)));
        when(solarClient.production(AUTH, "solar-system-1")).thenReturn(production(RECENT));
        when(weatherClient.current(AUTH, 5)).thenReturn(weather(RECENT));
        when(alertsClient.recent(AUTH, 5L, 5)).thenReturn(alerts(
                new AlertItemDTO(12L, "WATER_LEVEL_CRITICAL", "CRITICAL", "Niveau critique", RECENT, "NEW")));
        when(irrigationClient.recent(AUTH, 5, 0, 5)).thenReturn(irrigationHistory(2,
                new IrrigationOperationDTO(31L, null, 1L, 2L, "EXECUTED", "COMPLETED",
                        null, LocalDateTime.of(2026, 11, 21, 9, 30), LocalDateTime.of(2026, 11, 21, 9, 50),
                        20, null, 120.0)));
        when(irrigationClient.history(AUTH, 5, "RUNNING", 0, 1)).thenReturn(irrigationHistory(1));
        when(irrigationClient.history(AUTH, 5, "SCHEDULED", 0, 1)).thenReturn(irrigationHistory(2));
    }

    // ---------------------------------------------------------------- agregation

    @Test
    void waterIsCompleteWhenTheTankIsLinkedToTheFarm() {
        stubAllHealthy();
        when(waterClient.reservoirs(AUTH, 5)).thenReturn(List.of(
                new com.aquasol.dashboard.client.WaterReservoirDTO("tank-1", 5L)));
        when(waterClient.level(AUTH, "tank-1")).thenReturn(level(RECENT));
        when(waterClient.availability(AUTH, "tank-1")).thenReturn(availability(RECENT));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.waterSummary().status()).isEqualTo(DataStatus.AVAILABLE);
        assertThat(r.waterSummary().reason()).isNull();
        assertThat(r.waterSummary().data().availableLiters()).isEqualTo(380.0);
    }

    @Test
    void waterStaysPartialWhileNoTankIsLinkedToTheFarm() {
        stubAllHealthy(); // aucune cuve rattachee : le faux client renvoie une liste vide

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.waterSummary().status()).isEqualTo(DataStatus.PARTIAL);
        assertThat(r.waterSummary().reason()).isEqualTo("TANK_NOT_FARM_SCOPED");
    }

    @Test
    void aggregatesEverySourceIntoOneResponse() {
        stubAllHealthy();

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.generatedAt()).isEqualTo(NOW);
        assertThat(r.farmSummary().id()).isEqualTo(5L);
        assertThat(r.farmSummary().name()).isEqualTo("Ferme 5");
        assertThat(r.farmSummary().parcels().status()).isEqualTo(DataStatus.AVAILABLE);
        assertThat(r.farmSummary().parcels().data()).hasSize(1);
        assertThat(r.farmSummary().parcels().data().get(0).name()).isEqualTo("Parcelle 1");

        assertThat(r.waterSummary().status()).isEqualTo(DataStatus.PARTIAL);
        assertThat(r.waterSummary().asOf()).isEqualTo(RECENT);
        assertThat(r.waterSummary().data().levelPercent()).isEqualTo(42.5);
        assertThat(r.waterSummary().data().availableLiters()).isEqualTo(380.0);
        assertThat(r.waterSummary().data().belowCriticalLevel()).isFalse();

        assertThat(r.solarSummary().status()).isEqualTo(DataStatus.AVAILABLE);
        assertThat(r.solarSummary().data().currentPower()).isEqualTo(1250.0);
        assertThat(r.solarSummary().data().lastIntervalEnergy()).isEqualTo(104.2);
        assertThat(r.solarSummary().data().powerUnit()).isEqualTo("W");

        assertThat(r.weatherSummary().status()).isEqualTo(DataStatus.AVAILABLE);
        assertThat(r.weatherSummary().data().temperature()).isEqualTo(25.0);
        assertThat(r.weatherSummary().data().weatherCondition()).isEqualTo("Sunny");

        assertThat(r.recentAlerts().status()).isEqualTo(DataStatus.AVAILABLE);
        assertThat(r.recentAlerts().data()).hasSize(1);
        assertThat(r.recentAlerts().data().get(0).severity()).isEqualTo("CRITICAL");

        assertThat(r.irrigationSummary().data().runningCount()).isEqualTo(1L);
        assertThat(r.irrigationSummary().data().scheduledCount()).isEqualTo(2L);
        assertThat(r.irrigationSummary().data().recentOperations()).hasSize(1);
        assertThat(r.dataAvailability()).containsEntry("waterSummary", DataStatus.PARTIAL)
                .containsEntry("solarSummary", DataStatus.AVAILABLE)
                .containsEntry("weatherSummary", DataStatus.AVAILABLE)
                .containsEntry("recentAlerts", DataStatus.AVAILABLE);
    }

    @Test
    void forwardsTheCallersTokenToEveryService() {
        stubAllHealthy();

        service().build(AUTH, null);

        verify(farmClient).farms(AUTH);
        verify(farmClient).parcels(AUTH, 5);
        verify(waterClient).level(AUTH);
        verify(waterClient).availability(AUTH);
        verify(solarClient).installations(AUTH);
        verify(solarClient).production(AUTH, "solar-system-1");
        verify(weatherClient).current(AUTH, 5);
        verify(alertsClient).recent(AUTH, 5L, 5);
    }

    @Test
    void irrigationCountsAndRecentOperationsAreAggregated() {
        stubAllHealthy();

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.irrigationSummary().status()).isEqualTo(DataStatus.AVAILABLE);
        assertThat(r.irrigationSummary().data().runningCount()).isEqualTo(1L);
        assertThat(r.irrigationSummary().data().recentOperations()).hasSize(1);
    }

    // ---------------------------------------------------------------- pannes partielles

    @Test
    void anUnreachableServiceDoesNotFailTheWholeDashboard() {
        stubAllHealthy();
        when(waterClient.level(AUTH)).thenThrow(new ServiceCallException(0, "injoignable"));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.waterSummary().status()).isEqualTo(DataStatus.UNAVAILABLE);
        assertThat(r.waterSummary().reason()).isEqualTo("UNREACHABLE");
        assertThat(r.waterSummary().data()).isNull();
        assertThat(r.weatherSummary().status()).isEqualTo(DataStatus.AVAILABLE);
        assertThat(r.dataAvailability()).containsEntry("waterSummary", DataStatus.UNAVAILABLE)
                .containsEntry("weatherSummary", DataStatus.AVAILABLE);
    }

    @Test
    void aServerErrorIsReportedAsAnErrorNotAsMissingData() {
        stubAllHealthy();
        when(weatherClient.current(AUTH, 5)).thenThrow(new ServiceCallException(500, "boom"));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.weatherSummary().status()).isEqualTo(DataStatus.UNAVAILABLE);
        assertThat(r.weatherSummary().reason()).isEqualTo("ERROR");
    }

    @Test
    void aServiceThatRefusesAccessIsReportedAsRefused() {
        stubAllHealthy();
        when(alertsClient.recent(AUTH, 5L, 5)).thenThrow(new ServiceCallException(403, "interdit"));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.recentAlerts().status()).isEqualTo(DataStatus.UNAVAILABLE);
        assertThat(r.recentAlerts().reason()).isEqualTo("REFUSED");
    }

    @Test
    void aServiceWithoutDataIsReportedAsNoData() {
        stubAllHealthy();
        when(waterClient.level(AUTH)).thenThrow(new ServiceCallException(404, "pas de mesure"));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.waterSummary().status()).isEqualTo(DataStatus.NO_DATA);
        assertThat(r.waterSummary().data()).isNull();
    }

    @Test
    void anEmptyResponseIsNoDataAndNothingIsInvented() {
        stubAllHealthy();
        when(weatherClient.current(AUTH, 5)).thenReturn(null);

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.weatherSummary().status()).isEqualTo(DataStatus.NO_DATA);
        assertThat(r.weatherSummary().data()).isNull();
    }

    @Test
    void aSlowServiceBecomesATimeoutWithoutSlowingTheDashboard() {
        stubAllHealthy();
        when(weatherClient.current(AUTH, 5)).thenAnswer(invocation -> {
            Thread.sleep(1500);
            return weather(RECENT);
        });

        long start = System.nanoTime();
        DashboardResponseDTO r = service("solar-system-1", 200).build(AUTH, null);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(r.weatherSummary().status()).isEqualTo(DataStatus.UNAVAILABLE);
        assertThat(r.weatherSummary().reason()).isEqualTo("TIMEOUT");
        assertThat(r.waterSummary().status()).isEqualTo(DataStatus.PARTIAL);
        assertThat(elapsedMs).isLessThan(1200);
    }

    @Test
    void failingParcelsKeepTheFarm() {
        stubAllHealthy();
        when(farmClient.parcels(AUTH, 5)).thenThrow(new ServiceCallException(500, "boom"));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.farmSummary().id()).isEqualTo(5L);
        assertThat(r.farmSummary().parcels().status()).isEqualTo(DataStatus.UNAVAILABLE);
    }

    @Test
    void failingAvailabilityKeepsTheWaterLevel() {
        stubAllHealthy();
        when(waterClient.availability(AUTH)).thenThrow(new ServiceCallException(500, "boom"));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.waterSummary().status()).isEqualTo(DataStatus.PARTIAL);
        assertThat(r.waterSummary().data().levelPercent()).isEqualTo(42.5);
        assertThat(r.waterSummary().data().availableLiters()).isNull();
        assertThat(r.waterSummary().data().consumptionLitersPerHour()).isNull();
    }

    // ---------------------------------------------------------------- donnees anciennes ou absentes

    @Test
    void anOldMeasurementIsStaleButStillReturnedWithItsDate() {
        stubAllHealthy();
        Instant old = NOW.minusSeconds(30 * 60);
        when(waterClient.level(AUTH)).thenReturn(level(old));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.waterSummary().status()).isEqualTo(DataStatus.STALE);
        assertThat(r.waterSummary().asOf()).isEqualTo(old);
        assertThat(r.waterSummary().reason()).isEqualTo("OLDER_THAN_15_MINUTES_AND_TANK_NOT_FARM_SCOPED");
        assertThat(r.waterSummary().data().levelPercent()).isEqualTo(42.5);
    }

    @Test
    void solarWithoutMeasurementIsNoData() {
        stubAllHealthy();
        when(solarClient.installations(AUTH)).thenReturn(List.of(new SolarInstallationDTO("solar-system-1", 5L, RECENT)));
        when(solarClient.production(AUTH, "solar-system-1"))
                .thenReturn(new SolarProductionDTO("solar-system-1", null, null, "W", "Wh", null));

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.solarSummary().status()).isEqualTo(DataStatus.NO_DATA);
        assertThat(r.solarSummary().reason()).isEqualTo("NO_MEASUREMENT");
    }

    @Test
    void solarIsNoDataWhenTheFarmHasNoInstallation() {
        when(farmClient.farms(AUTH)).thenReturn(List.of(farm(5)));
        when(farmClient.parcels(AUTH, 5)).thenReturn(List.of());
        when(waterClient.level(AUTH)).thenReturn(level(RECENT));
        when(waterClient.availability(AUTH)).thenReturn(availability(RECENT));
        when(weatherClient.current(AUTH, 5)).thenReturn(weather(RECENT));
        when(alertsClient.recent(AUTH, 5L, 5)).thenReturn(alerts());
        when(solarClient.installations(AUTH)).thenReturn(List.of());

        DashboardResponseDTO r = service("", 2000).build(AUTH, null);

        assertThat(r.solarSummary().status()).isEqualTo(DataStatus.NO_DATA);
        assertThat(r.solarSummary().reason()).isEqualTo("NO_INSTALLATION_FOR_FARM");
        verify(solarClient).installations(AUTH);
    }

    @Test
    void noAlertIsAValidStateNotMissingData() {
        stubAllHealthy();
        when(alertsClient.recent(AUTH, 5L, 5)).thenReturn(alerts());

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.recentAlerts().status()).isEqualTo(DataStatus.AVAILABLE);
        assertThat(r.recentAlerts().data()).isEmpty();
    }

    // ---------------------------------------------------------------- choix de l exploitation

    @Test
    void picksTheFarmWithTheSmallestIdByDefault() {
        when(farmClient.farms(AUTH)).thenReturn(List.of(farm(9), farm(5)));
        when(farmClient.parcels(AUTH, 5)).thenReturn(List.of());

        DashboardResponseDTO r = service().build(AUTH, null);

        assertThat(r.farmSummary().id()).isEqualTo(5L);
    }

    @Test
    void acceptsARequestedFarmOfTheUser() {
        when(farmClient.farms(AUTH)).thenReturn(List.of(farm(9), farm(5)));
        when(farmClient.parcels(AUTH, 9)).thenReturn(List.of());

        DashboardResponseDTO r = service().build(AUTH, 9L);

        assertThat(r.farmSummary().id()).isEqualTo(9L);
    }

    @Test
    void refusesAFarmThatIsNotTheUsers() {
        when(farmClient.farms(AUTH)).thenReturn(List.of(farm(5)));

        assertThatThrownBy(() -> service().build(AUTH, 77L)).isInstanceOf(FarmAccessDeniedException.class);
    }

    @Test
    void failsWhenTheUserHasNoFarm() {
        when(farmClient.farms(AUTH)).thenReturn(List.of());

        assertThatThrownBy(() -> service().build(AUTH, null)).isInstanceOf(NoFarmException.class);
    }

    @Test
    void failsWhenTheFarmServiceIsDown() {
        when(farmClient.farms(AUTH)).thenThrow(new ServiceCallException(0, "injoignable"));

        assertThatThrownBy(() -> service().build(AUTH, null)).isInstanceOf(FarmServiceUnavailableException.class);
    }
}
