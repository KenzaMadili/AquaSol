package com.aquasol.water.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import com.aquasol.water.measurement.WaterMeasurement;
import com.aquasol.water.measurement.WaterMeasurementRepository;
import com.aquasol.water.support.TestTokens;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Test de bout en bout (securite + API + JPA sur H2). RabbitMQ n'est pas demarre : l'ecoute est desactivee.
 * MockMvc est construit a la main (avec la chaine de securite reelle) pour ne pas dependre
 * d'annotations de test qui changent d'une version de Spring Boot a l'autre.
 */
@SpringBootTest(properties = {
        "jwt.secret=" + TestTokens.SECRET,
        "spring.datasource.url=jdbc:h2:mem:watertest;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class WaterApiTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilterChain;
    @Autowired
    private WaterMeasurementRepository repository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
        repository.deleteAll();
    }

    private static String farmer() {
        return "Bearer " + TestTokens.token(1, "AGRICULTEUR");
    }

    private void seed() {
        // 4 mesures, une toutes les 15 min, debit de consommation 100 -> 400 L/h
        String[] times = {"08:00", "08:15", "08:30", "08:45"};
        double[] rates = {100, 200, 300, 400};
        for (int i = 0; i < 4; i++) {
            repository.save(new WaterMeasurement("tank-1", Instant.parse("2026-11-12T" + times[i] + ":00Z"),
                    1000, 400 + i * 50, 40 + i * 5, 300 + i * 50, rates[i]));
        }
    }

    @Test
    void levelReturnsLatestMeasurementForFarmer() throws Exception {
        seed();
        mockMvc.perform(get("/api/water/level").header("Authorization", farmer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tankId").value("tank-1"))
                .andExpect(jsonPath("$.timestamp").value("2026-11-12T08:45:00Z"))
                .andExpect(jsonPath("$.capacityLiters").value(1000.0))
                .andExpect(jsonPath("$.levelLiters").value(550.0))
                .andExpect(jsonPath("$.levelPercent").value(55.0))
                .andExpect(jsonPath("$.criticalLevelPercent").value(30.0)) // seuil par defaut depuis le sprint 4
                .andExpect(jsonPath("$.belowCriticalLevel").value(false));
    }

    @Test
    void adminHasNoAccessToFarmWaterData() throws Exception {
        seed();
        String admin = "Bearer " + TestTokens.token(9, "ADMIN");
        // Moindre privilege : l'administrateur gere les comptes, pas les donnees agricoles.
        mockMvc.perform(get("/api/water/level").header("Authorization", admin)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/water/level").header("Authorization", admin)).andExpect(status().isForbidden());
    }

    @Test
    void requestsWithoutValidTokenAreRejectedWith401() throws Exception {
        seed();
        mockMvc.perform(get("/api/water/level")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/water/level")
                        .header("Authorization", "Bearer " + TestTokens.expired(1, "AGRICULTEUR")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/water/level")
                        .header("Authorization", "Bearer " + TestTokens.signedWithWrongSecret(1, "AGRICULTEUR")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returns404WhenNoMeasurementYet() throws Exception {
        mockMvc.perform(get("/api/water/level").header("Authorization", farmer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/water/availability").header("Authorization", farmer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/water/history").header("Authorization", farmer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownTankReturns404() throws Exception {
        seed();
        mockMvc.perform(get("/api/water/level").param("tankId", "inconnu").header("Authorization", farmer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void availabilityReturnsAvailableWaterAndConsumption() throws Exception {
        seed();
        mockMvc.perform(get("/api/water/availability").header("Authorization", farmer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableLiters").value(450.0))
                .andExpect(jsonPath("$.consumptionLitersPerHour").value(400.0))
                .andExpect(jsonPath("$.consumedLitersLast24h").value(187.5));
    }

    @Test
    void historyReturnsChronologicalPointsByDefault() throws Exception {
        seed();
        mockMvc.perform(get("/api/water/history").header("Authorization", farmer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(4))
                .andExpect(jsonPath("$.totalInPeriod").value(4))
                .andExpect(jsonPath("$.sampled").value(false))
                .andExpect(jsonPath("$.points[0].timestamp").value("2026-11-12T08:00:00Z"))
                .andExpect(jsonPath("$.points[3].timestamp").value("2026-11-12T08:45:00Z"))
                .andExpect(jsonPath("$.points[3].consumptionLitersPerHour").value(400.0));
    }

    @Test
    void historyHonoursPeriodAndLimit() throws Exception {
        seed();
        // limit=2 sur 4 mesures : 2 points repartis sur la periode (premier et dernier), sampled = true
        mockMvc.perform(get("/api/water/history").param("limit", "2").header("Authorization", farmer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.totalInPeriod").value(4))
                .andExpect(jsonPath("$.sampled").value(true))
                .andExpect(jsonPath("$.points[0].timestamp").value("2026-11-12T08:00:00Z"))
                .andExpect(jsonPath("$.points[1].timestamp").value("2026-11-12T08:45:00Z"));

        mockMvc.perform(get("/api/water/history")
                        .param("from", "2026-11-12T08:10:00Z").param("to", "2026-11-12T08:20:00Z")
                        .header("Authorization", farmer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.points[0].timestamp").value("2026-11-12T08:15:00Z"));
    }

    @Test
    void historyRejectsInvalidParameters() throws Exception {
        seed();
        mockMvc.perform(get("/api/water/history").param("limit", "0").header("Authorization", farmer()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/water/history").param("limit", "abc").header("Authorization", farmer()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/water/history").param("from", "hier").header("Authorization", farmer()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/water/history")
                        .param("from", "2026-11-12T10:00:00Z").param("to", "2026-11-12T09:00:00Z")
                        .header("Authorization", farmer()))
                .andExpect(status().isBadRequest());
    }
}
