package com.aquasol.notification.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import com.aquasol.notification.farm.FarmDirectory;
import com.aquasol.notification.farm.FarmServiceException;
import com.aquasol.notification.support.TestTokens;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Test de bout en bout (securite + API + JPA sur H2). RabbitMQ n est pas demarre. Le Farm Service est remplace
 * par un faux annuaire : on controle quelles exploitations appartiennent a l utilisateur.
 */
@SpringBootTest(properties = {
        "jwt.secret=" + TestTokens.SECRET,
        "spring.datasource.url=jdbc:h2:mem:notificationapi;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class AlertApiTest {

    static class FakeFarmDirectory implements FarmDirectory {
        volatile List<Long> farmIds = List.of();
        volatile boolean down;
        volatile String lastAuthorization;

        @Override
        public List<Long> farmIdsOf(String authorization) {
            lastAuthorization = authorization;
            if (down) {
                throw new FarmServiceException("Farm Service is unavailable", 503);
            }
            return farmIds;
        }
    }

    @TestConfiguration
    static class FarmTestConfig {
        @Bean
        @Primary
        FakeFarmDirectory fakeFarmDirectory() {
            return new FakeFarmDirectory();
        }
    }

    @Autowired
    private WebApplicationContext context;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilterChain;
    @Autowired
    private AlertRepository repository;
    @Autowired
    private FakeFarmDirectory farms;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
        repository.deleteAll();
        farms.farmIds = List.of();
        farms.down = false;
        farms.lastAuthorization = null;
    }

    private static String farmerToken() {
        return "Bearer " + TestTokens.token(7, "AGRICULTEUR");
    }

    private void save(String eventId, long farmId, AlertType type, AlertSeverity severity, String message) {
        repository.save(new Alert(eventId, farmId, "water-service", type, severity, message,
                Instant.parse("2026-11-20T10:00:00Z"), "{\"secretLikeField\":\"x\"}"));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/alerts")).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsAnInvalidToken() throws Exception {
        mockMvc.perform(get("/api/alerts").header("Authorization",
                        "Bearer " + TestTokens.signedWithWrongSecret(7, "AGRICULTEUR")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/alerts").header("Authorization",
                        "Bearer " + TestTokens.expired(7, "AGRICULTEUR")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsTheAdmin() throws Exception {
        mockMvc.perform(get("/api/alerts").header("Authorization", "Bearer " + TestTokens.token(1, "ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void returnsOnlyTheAlertsOfTheUsersFarmsNewestFirst() throws Exception {
        farms.farmIds = List.of(5L);
        save("e1", 5, AlertType.WATER_LEVEL_CRITICAL, AlertSeverity.CRITICAL, "premiere");
        save("e2", 6, AlertType.PUMP_ANOMALY, AlertSeverity.WARNING, "autre exploitation");
        save("e3", 5, AlertType.WEATHER_EVENT, AlertSeverity.INFO, "derniere");

        mockMvc.perform(get("/api/alerts").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].message").value("derniere"))
                .andExpect(jsonPath("$.items[1].message").value("premiere"))
                .andExpect(jsonPath("$.items[0].farmId").value(5))
                .andExpect(jsonPath("$.items[0].sourceService").value("water-service"))
                .andExpect(jsonPath("$.items[0].alertType").value("WEATHER_EVENT"))
                .andExpect(jsonPath("$.items[0].severity").value("INFO"))
                .andExpect(jsonPath("$.items[0].status").value("NEW"))
                .andExpect(jsonPath("$.items[0].createdAt").exists())
                // le champ technique metadata n est jamais expose, ni l identifiant d evenement
                .andExpect(jsonPath("$.items[0].metadata").doesNotExist())
                .andExpect(jsonPath("$.items[0].eventId").doesNotExist());
    }

    @Test
    void forwardsTheCallersTokenToTheFarmService() throws Exception {
        farms.farmIds = List.of(5L);
        String token = farmerToken();

        mockMvc.perform(get("/api/alerts").header("Authorization", token)).andExpect(status().isOk());

        assertThat(farms.lastAuthorization).isEqualTo(token);
    }

    @Test
    void filtersBySeverityAndStatus() throws Exception {
        farms.farmIds = List.of(5L);
        save("e1", 5, AlertType.WATER_LEVEL_CRITICAL, AlertSeverity.CRITICAL, "critique");
        save("e2", 5, AlertType.PUMP_ANOMALY, AlertSeverity.WARNING, "avertissement");

        mockMvc.perform(get("/api/alerts").param("severity", "CRITICAL").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].message").value("critique"));

        mockMvc.perform(get("/api/alerts").param("status", "READ").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        mockMvc.perform(get("/api/alerts").param("severity", "WARNING").param("status", "NEW")
                        .header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void paginates() throws Exception {
        farms.farmIds = List.of(5L);
        save("e1", 5, AlertType.WATER_LEVEL_CRITICAL, AlertSeverity.CRITICAL, "a");
        save("e2", 5, AlertType.PUMP_ANOMALY, AlertSeverity.WARNING, "b");
        save("e3", 5, AlertType.WEATHER_EVENT, AlertSeverity.INFO, "c");

        mockMvc.perform(get("/api/alerts").param("size", "2").param("page", "1").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void returnsAnEmptyPageWhenTheUserHasNoFarm() throws Exception {
        save("e1", 5, AlertType.WATER_LEVEL_CRITICAL, AlertSeverity.CRITICAL, "a");

        mockMvc.perform(get("/api/alerts").header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void rejectsInvalidParameters() throws Exception {
        farms.farmIds = List.of(5L);
        mockMvc.perform(get("/api/alerts").param("size", "0").header("Authorization", farmerToken()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/alerts").param("size", "101").header("Authorization", farmerToken()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/alerts").param("page", "-1").header("Authorization", farmerToken()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/alerts").param("severity", "GRAVE").header("Authorization", farmerToken()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void answers503WhenTheFarmServiceIsDown() throws Exception {
        farms.down = true;

        mockMvc.perform(get("/api/alerts").header("Authorization", farmerToken()))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void cannotCreateAlertsThroughTheApi() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/alerts")
                        .header("Authorization", farmerToken())
                        .contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanMarkAlertAsReadAndChangeIsPersisted() throws Exception {
        farms.farmIds = List.of(5L);
        Alert alert = repository.save(new Alert("status-event", 5L, "water-service",
                AlertType.WATER_LEVEL_CRITICAL, AlertSeverity.WARNING, "Niveau bas",
                Instant.parse("2026-11-20T10:00:00Z"), null));

        mockMvc.perform(patch("/api/alerts/{id}/status", alert.getId()).header("Authorization", farmerToken())
                        .contentType("application/json").content("{\"status\":\"READ\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READ"));

        assertThat(repository.findById(alert.getId()).orElseThrow().getStatus()).isEqualTo(AlertStatus.READ);
    }

    @Test
    void cannotChangeAlertStatusForAnotherFarm() throws Exception {
        farms.farmIds = List.of(5L);
        Alert alert = repository.save(new Alert("foreign-status-event", 6L, "water-service",
                AlertType.WATER_LEVEL_CRITICAL, AlertSeverity.WARNING, "Niveau bas",
                Instant.parse("2026-11-20T10:00:00Z"), null));

        mockMvc.perform(patch("/api/alerts/{id}/status", alert.getId()).header("Authorization", farmerToken())
                        .contentType("application/json").content("{\"status\":\"READ\"}"))
                .andExpect(status().isForbidden());
    }
}
