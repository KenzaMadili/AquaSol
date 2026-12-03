package com.aquasol.dashboard.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.aquasol.dashboard.support.StubServer;
import com.aquasol.dashboard.support.TestTokens;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Test de bout en bout : securite + controleur + service + VRAIS clients HTTP, face a de faux services
 * (serveur HTTP local). On verifie la reponse globale, les pannes partielles, les delais et le JWT transmis.
 */
@SpringBootTest(properties = {
        "jwt.secret=" + TestTokens.SECRET,
        "dashboard.http.connect-timeout-ms=500",
        "dashboard.http.read-timeout-ms=600",
        "dashboard.section-timeout-ms=3000"
})
class DashboardApiTest {

    private static final StubServer STUBS = new StubServer();

    @DynamicPropertySource
    static void serviceUrls(DynamicPropertyRegistry registry) {
        String url = STUBS.baseUrl();
        registry.add("dashboard.services.farm.base-url", () -> url);
        registry.add("dashboard.services.water.base-url", () -> url);
        registry.add("dashboard.services.weather.base-url", () -> url);
        registry.add("dashboard.services.solar.base-url", () -> url);
        registry.add("dashboard.services.notification.base-url", () -> url);
        registry.add("dashboard.services.irrigation.base-url", () -> url);
        for (String name : java.util.List.of("user", "farm", "water", "weather", "solar", "notification", "simulation", "irrigation", "dashboard", "gateway")) {
            registry.add("dashboard.health.services." + name, () -> url);
        }
    }

    @AfterAll
    static void stopStubs() {
        STUBS.stop();
    }

    @Autowired
    private WebApplicationContext context;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilterChain;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
        STUBS.clear();
        stubHealthyServices();
    }

    private static String farmerToken() {
        return "Bearer " + TestTokens.token(7, "AGRICULTEUR");
    }

    private static String minutesAgo(int minutes) {
        return Instant.now().minus(minutes, ChronoUnit.MINUTES).toString();
    }

    private static void stubHealthyServices() {
        STUBS.stub("/actuator/health", 200, "{\"status\":\"UP\"}");
        STUBS.stub("/api/farms", 200, """
                [{"id":9,"name":"Autre ferme","location":"Agadir","areaHectares":5,"ownerId":7},
                 {"id":5,"name":"Ferme A","location":"Marrakech","areaHectares":12.5,"ownerId":7}]""");
        STUBS.stub("/api/farms/5/parcels", 200, """
                [{"id":1,"farmId":5,"name":"Parcelle 1","location":"Nord","areaHectares":3.2}]""");
        STUBS.stub("/api/water/level", 200, """
                {"tankId":"tank-1","timestamp":"%s","capacityLiters":1000.0,"levelLiters":425.0,
                 "levelPercent":42.5,"criticalLevelPercent":20.0,"belowCriticalLevel":false}""".formatted(minutesAgo(1)));
        STUBS.stub("/api/water/availability", 200, """
                {"tankId":"tank-1","timestamp":"%s","availableLiters":380.0,"consumptionLitersPerHour":30.0,
                 "consumedLitersLast24h":700.0,"windowStart":"%s"}""".formatted(minutesAgo(1), minutesAgo(1000)));
        STUBS.stub("/api/solar/installations", 200, """
                [{"installationId":"solar-system-1","farmId":5,"firstSeenAt":"%s"}]"""
                .formatted(minutesAgo(60)));
        STUBS.stub("/api/solar/installations/solar-system-1/production", 200, """
                {"installationId":"solar-system-1","currentPower":1250.0,"energyProduced":104.2,
                 "powerUnit":"W","energyUnit":"Wh","measuredAt":"%s"}""".formatted(minutesAgo(1)));
        STUBS.stub("/api/weather/current", 200, """
                {"farmId":5,"location":"Marrakech, Morocco","latitude":31.6,"longitude":-8.0,"temperature":25.0,
                 "humidity":40,"windSpeed":12.0,"precipitation":0.0,"weatherCondition":"Sunny",
                 "observedAt":"%s","retrievedAt":"%s","source":"WeatherAPI.com"}""".formatted(minutesAgo(5), minutesAgo(5)));
        STUBS.stub("/api/alerts", 200, """
                {"items":[{"id":12,"farmId":5,"sourceService":"water-service","alertType":"WATER_LEVEL_CRITICAL",
                 "severity":"CRITICAL","message":"Niveau d eau critique","createdAt":"%s","status":"NEW"}],
                 "page":0,"size":5,"totalElements":1,"totalPages":1}""".formatted(minutesAgo(2)));
        STUBS.stub("/api/irrigation/history", 200, """
                {"farmId":5,"parcelId":null,"operations":[{"irrigationId":31,"scheduleId":null,
                "parcelId":1,"pumpId":2,"operationType":"EXECUTED","status":"COMPLETED",
                "scheduledAt":null,"startedAt":"2026-11-24T09:45:00","stoppedAt":"2026-11-24T10:00:00",
                "durationMinutes":15,"plannedDurationMinutes":null,"waterVolume":120.0}],
                "totalElements":1,"page":0,"size":5,"totalPages":1}"""
        );
    }

    // ---------------------------------------------------------------- securite

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsAnInvalidToken() throws Exception {
        mockMvc.perform(get("/api/dashboard").header("Authorization",
                        "Bearer " + TestTokens.signedWithWrongSecret(7, "AGRICULTEUR")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dashboard").header("Authorization",
                        "Bearer " + TestTokens.expired(7, "AGRICULTEUR")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsTheAdmin() throws Exception {
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + TestTokens.token(1, "ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void serviceHealthIsAvailableOnlyToAdminsAndFailuresArePerService() throws Exception {
        mockMvc.perform(get("/api/admin/services/health"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/services/health").header("Authorization", farmerToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/services/health")
                        .header("Authorization", "Bearer " + TestTokens.token(1, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].status").value("UP"))
                .andExpect(jsonPath("$[0].checkedAt").exists());
    }

    // ---------------------------------------------------------------- reponse globale

    @Test
    void returnsTheWholeDashboardInOneCall() throws Exception {
        mockMvc.perform(get("/api/dashboard").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generatedAt").exists())
                .andExpect(jsonPath("$.farmSummary.id").value(5))
                .andExpect(jsonPath("$.farmSummary.name").value("Ferme A"))
                .andExpect(jsonPath("$.farmSummary.parcels.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.farmSummary.parcels.data[0].name").value("Parcelle 1"))
                .andExpect(jsonPath("$.waterSummary.status").value("PARTIAL"))
                .andExpect(jsonPath("$.waterSummary.reason").value("TANK_NOT_FARM_SCOPED"))
                .andExpect(jsonPath("$.waterSummary.data.levelPercent").value(42.5))
                .andExpect(jsonPath("$.waterSummary.data.availableLiters").value(380.0))
                .andExpect(jsonPath("$.solarSummary.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.solarSummary.data.currentPower").value(1250.0))
                .andExpect(jsonPath("$.weatherSummary.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.weatherSummary.data.temperature").value(25.0))
                .andExpect(jsonPath("$.weatherSummary.data.weatherCondition").value("Sunny"))
                .andExpect(jsonPath("$.irrigationSummary.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.irrigationSummary.data.runningCount").value(1))
                .andExpect(jsonPath("$.irrigationSummary.data.scheduledCount").value(1))
                .andExpect(jsonPath("$.recentAlerts.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.recentAlerts.data[0].message").value("Niveau d eau critique"))
                .andExpect(jsonPath("$.dataAvailability.waterSummary").value("PARTIAL"))
                .andExpect(jsonPath("$.dataAvailability.irrigationSummary").value("AVAILABLE"));
    }

    @Test
    void forwardsTheUsersTokenToTheOtherServices() throws Exception {
        String token = farmerToken();

        mockMvc.perform(get("/api/dashboard").header("Authorization", token)).andExpect(status().isOk());

        assertThat(STUBS.authorizationSeenOn("/api/farms")).isEqualTo(token);
        assertThat(STUBS.authorizationSeenOn("/api/water/level")).isEqualTo(token);
        assertThat(STUBS.authorizationSeenOn("/api/weather/current")).isEqualTo(token);
        assertThat(STUBS.authorizationSeenOn("/api/solar/installations")).isEqualTo(token);
        assertThat(STUBS.authorizationSeenOn("/api/alerts")).isEqualTo(token);
        assertThat(STUBS.authorizationSeenOn("/api/irrigation/history")).isEqualTo(token);
    }

    // ---------------------------------------------------------------- pannes partielles et delais

    @Test
    void oneFailingServiceDoesNotFailTheDashboard() throws Exception {
        STUBS.stub("/api/water/level", 500, "{}");

        mockMvc.perform(get("/api/dashboard").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waterSummary.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.waterSummary.reason").value("ERROR"))
                .andExpect(jsonPath("$.waterSummary.data").doesNotExist())
                .andExpect(jsonPath("$.weatherSummary.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.farmSummary.id").value(5));
    }

    @Test
    void aSlowServiceIsCutByTheTimeoutAndDoesNotBlockTheDashboard() throws Exception {
        STUBS.stub("/api/weather/current", 200, "{}", 3000); // bien plus lent que le delai de lecture (600 ms)

        long start = System.nanoTime();
        mockMvc.perform(get("/api/dashboard").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weatherSummary.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.weatherSummary.reason").value("UNREACHABLE"))
                .andExpect(jsonPath("$.waterSummary.status").value("PARTIAL"));
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(elapsedMs).isLessThan(2500);
    }

    @Test
    void aServiceWithoutDataIsNoData() throws Exception {
        STUBS.stub("/api/solar/installations/solar-system-1/production", 404, "{}");

        mockMvc.perform(get("/api/dashboard").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solarSummary.status").value("NO_DATA"));
    }

    @Test
    void anOldMeasurementIsStale() throws Exception {
        STUBS.stub("/api/water/level", 200, """
                {"tankId":"tank-1","timestamp":"%s","capacityLiters":1000.0,"levelLiters":425.0,
                 "levelPercent":42.5,"criticalLevelPercent":20.0,"belowCriticalLevel":false}""".formatted(minutesAgo(120)));

        mockMvc.perform(get("/api/dashboard").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waterSummary.status").value("STALE"))
                .andExpect(jsonPath("$.waterSummary.asOf").exists())
                .andExpect(jsonPath("$.waterSummary.data.levelPercent").value(42.5));
    }

    // ---------------------------------------------------------------- choix de l exploitation

    @Test
    void answers503WhenTheFarmServiceIsDown() throws Exception {
        STUBS.stub("/api/farms", 500, "{}");

        mockMvc.perform(get("/api/dashboard").header("Authorization", farmerToken()))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void answers404WhenTheUserHasNoFarm() throws Exception {
        STUBS.stub("/api/farms", 200, "[]");

        mockMvc.perform(get("/api/dashboard").header("Authorization", farmerToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void answers403ForAFarmThatIsNotTheUsers() throws Exception {
        mockMvc.perform(get("/api/dashboard").param("farmId", "77").header("Authorization", farmerToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void selectsARequestedFarmOfTheUser() throws Exception {
        // la ferme 9 est a l utilisateur, mais ses parcelles ne sont pas declarees : 404 du Farm Service = NO_DATA
        mockMvc.perform(get("/api/dashboard").param("farmId", "9").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmSummary.id").value(9))
                .andExpect(jsonPath("$.farmSummary.parcels.status").value("NO_DATA"));
    }

    @Test
    void rejectsAMalformedFarmId() throws Exception {
        mockMvc.perform(get("/api/dashboard").param("farmId", "abc").header("Authorization", farmerToken()))
                .andExpect(status().isBadRequest());
    }
}
