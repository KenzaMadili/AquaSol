package com.aquasol.farm.farm;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.aquasol.farm.security.JwtService;
import com.aquasol.farm.security.SecurityConfig;
import com.aquasol.farm.support.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FarmController.class)
@Import({SecurityConfig.class, JwtService.class})
@TestPropertySource(properties = "jwt.secret=" + TestTokens.SECRET)
class FarmControllerTest {

    private static final String VALID_BODY =
            "{\"name\":\"Ferme Nord\",\"location\":\"Marrakech\",\"areaHectares\":12.5}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FarmService service;

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static FarmResponse sample(long ownerId) {
        return new FarmResponse(1L, "Ferme Nord", "Marrakech", new BigDecimal("12.5"), ownerId,
                Instant.parse("2026-11-05T10:00:00Z"), Instant.parse("2026-11-05T10:00:00Z"));
    }

    // ---------- authentification ----------

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/farms")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithWrongSecretReturns401() throws Exception {
        mockMvc.perform(get("/api/farms")
                        .header("Authorization", bearer(TestTokens.signedWithWrongSecret(1, "AGRICULTEUR"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/farms")
                        .header("Authorization", bearer(TestTokens.expired(1, "AGRICULTEUR"))))
                .andExpect(status().isUnauthorized());
    }

    // ---------- autorisation par role ----------

    @Test
    void adminRoleIsForbidden() throws Exception {
        mockMvc.perform(get("/api/farms")
                        .header("Authorization", bearer(TestTokens.token(1, "ADMIN"))))
                .andExpect(status().isForbidden());
    }

    // ---------- CRUD ----------

    @Test
    void farmerCanCreateAndOwnerComesFromToken() throws Exception {
        when(service.create(eq(1L), any(FarmRequest.class))).thenReturn(sample(1L));

        mockMvc.perform(post("/api/farms")
                        .header("Authorization", bearer(TestTokens.token(1, "AGRICULTEUR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Ferme Nord"))
                .andExpect(jsonPath("$.ownerId").value(1));

        verify(service).create(eq(1L), any(FarmRequest.class));
    }

    @Test
    void farmerListsOnlyHisFarms() throws Exception {
        when(service.list(5L)).thenReturn(List.of(sample(5L)));

        mockMvc.perform(get("/api/farms")
                        .header("Authorization", bearer(TestTokens.token(5, "AGRICULTEUR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ownerId").value(5));

        verify(service).list(5L);
    }

    @Test
    void invalidBodyReturns400WithFieldDetails() throws Exception {
        mockMvc.perform(post("/api/farms")
                        .header("Authorization", bearer(TestTokens.token(1, "AGRICULTEUR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"location\":\"\",\"areaHectares\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.name").exists())
                .andExpect(jsonPath("$.details.location").exists())
                .andExpect(jsonPath("$.details.areaHectares").exists());
    }

    @Test
    void unknownFarmReturns404() throws Exception {
        when(service.get(1L, 99L)).thenThrow(new FarmNotFoundException(99L));

        mockMvc.perform(get("/api/farms/99")
                        .header("Authorization", bearer(TestTokens.token(1, "AGRICULTEUR"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/farms/1")
                        .header("Authorization", bearer(TestTokens.token(1, "AGRICULTEUR"))))
                .andExpect(status().isNoContent());

        verify(service).delete(1L, 1L);
    }
}
