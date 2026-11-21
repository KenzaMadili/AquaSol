package com.aquasol.notification.alert;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

/** AQUA-41 : GET /api/alerts/{alertId} de bout en bout (securite + API + JPA sur H2, RabbitMQ non demarre). */
@SpringBootTest(properties = {
        "jwt.secret=" + TestTokens.SECRET,
        "spring.datasource.url=jdbc:h2:mem:alertdetailsapi;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class AlertDetailsApiTest {

    static class FakeFarmDirectory implements FarmDirectory {
        volatile List<Long> farmIds = List.of();
        volatile boolean down;

        @Override
        public List<Long> farmIdsOf(String authorization) {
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
    }

    private static String farmerToken() {
        return "Bearer " + TestTokens.token(7, "AGRICULTEUR");
    }

    private long save(String eventId, long farmId, String metadata) {
        return repository.save(new Alert(eventId, farmId, "water-service", AlertType.WATER_LEVEL_CRITICAL,
                AlertSeverity.CRITICAL, "Niveau d'eau critique", Instant.parse("2026-11-20T10:00:00Z"),
                metadata)).getId();
    }

    @Test
    void requiresAuthentication() throws Exception {
        long id = save("e1", 5, null);

        mockMvc.perform(get("/api/alerts/{id}", id)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsInvalidAndExpiredTokens() throws Exception {
        long id = save("e1", 5, null);

        mockMvc.perform(get("/api/alerts/{id}", id).header("Authorization",
                        "Bearer " + TestTokens.signedWithWrongSecret(7, "AGRICULTEUR")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/alerts/{id}", id).header("Authorization",
                        "Bearer " + TestTokens.expired(7, "AGRICULTEUR")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsTheAdmin() throws Exception {
        long id = save("e1", 5, null);

        mockMvc.perform(get("/api/alerts/{id}", id).header("Authorization", "Bearer " + TestTokens.token(1, "ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void returnsTheDetailsOfAnAlertOfTheUsersFarm() throws Exception {
        farms.farmIds = List.of(5L);
        long id = save("e1", 5, "{\"level\":\"12\",\"threshold\":\"20\"}");

        mockMvc.perform(get("/api/alerts/{id}", id).header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.farmId").value(5))
                .andExpect(jsonPath("$.sourceService").value("water-service"))
                .andExpect(jsonPath("$.alertType").value("WATER_LEVEL_CRITICAL"))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.message").value("Niveau d'eau critique"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.occurredAt").exists())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.contextSummary.level").value("12"))
                .andExpect(jsonPath("$.contextSummary.threshold").value("20"));
    }

    @Test
    void exposesNoSensitiveOrTechnicalData() throws Exception {
        farms.farmIds = List.of(5L);
        long id = save("evt-secret-id", 5, "{\"level\":\"12\",\"dbPassword\":\"hunter2\",\"secretLikeField\":\"x\"}");

        mockMvc.perform(get("/api/alerts/{id}", id).header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contextSummary.level").value("12"))
                .andExpect(jsonPath("$.contextSummary.dbPassword").doesNotExist())
                .andExpect(jsonPath("$.contextSummary.secretLikeField").doesNotExist())
                .andExpect(jsonPath("$.metadata").doesNotExist())
                .andExpect(jsonPath("$.eventId").doesNotExist());
    }

    @Test
    void returnsAnEmptyContextWhenThereIsNone() throws Exception {
        farms.farmIds = List.of(5L);
        long id = save("e1", 5, null);

        mockMvc.perform(get("/api/alerts/{id}", id).header("Authorization", farmerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contextSummary").isEmpty());
    }

    @Test
    void answers404ForAnUnknownAlert() throws Exception {
        farms.farmIds = List.of(5L);

        mockMvc.perform(get("/api/alerts/{id}", 999999).header("Authorization", farmerToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void answers403WhenTheAlertBelongsToAnotherFarm() throws Exception {
        farms.farmIds = List.of(5L);
        long id = save("e1", 6, "{\"level\":\"12\"}");

        mockMvc.perform(get("/api/alerts/{id}", id).header("Authorization", farmerToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.contextSummary").doesNotExist())
                .andExpect(jsonPath("$.message").value("Acces refuse a cette alerte"));
    }

    @Test
    void answers400ForANonNumericId() throws Exception {
        mockMvc.perform(get("/api/alerts/abc").header("Authorization", farmerToken()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void answers503WhenTheFarmServiceIsDown() throws Exception {
        long id = save("e1", 5, null);
        farms.down = true;

        mockMvc.perform(get("/api/alerts/{id}", id).header("Authorization", farmerToken()))
                .andExpect(status().isServiceUnavailable());
    }
}
