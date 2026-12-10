package com.aquasol.irrigation.recommendation.controller;

import com.aquasol.irrigation.recommendation.dto.GenerateRecommendationRequest;
import com.aquasol.irrigation.recommendation.dto.RecommendationResponse;
import com.aquasol.irrigation.recommendation.enums.RecommendationStatus;
import com.aquasol.irrigation.recommendation.service.RecommendationService;
import com.aquasol.irrigation.security.AuthenticatedUser;
import com.aquasol.irrigation.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RecommendationController.class)
@Import(com.aquasol.irrigation.security.SecurityConfig.class)
class RecommendationControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean RecommendationService recommendationService;
    @MockitoBean JwtService jwtService;

    @Test
    void generationRequiresAuthentication() throws Exception {
        mvc.perform(post("/api/irrigation/recommendations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parcelId\":2}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(recommendationService);
    }

    @Test
    void generationRejectsAdministratorRole() throws Exception {
        when(jwtService.parse("admin-token")).thenReturn(new AuthenticatedUser(7L, "admin@example.test", "ADMIN"));
        mvc.perform(post("/api/irrigation/recommendations")
                        .header("Authorization", "Bearer admin-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parcelId\":2}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(recommendationService);
    }

    @Test
    void authenticatedFarmerCanGenerateAndReceivesResponseDto() throws Exception {
        when(jwtService.parse("farmer-token")).thenReturn(new AuthenticatedUser(7L, "farmer@example.test", "AGRICULTEUR"));
        when(recommendationService.generate(any(GenerateRecommendationRequest.class), eq(7L), eq("Bearer farmer-token")))
                .thenReturn(new RecommendationResponse(10L, 1L, 2L, "Nord", true, 5, 50.0,
                        "Humidité sous le seuil validé.", RecommendationStatus.READY, Instant.parse("2030-01-01T12:00:00Z"),
                        null, null, null, null, null, null, null, null, null, null));

        mvc.perform(post("/api/irrigation/recommendations")
                        .header("Authorization", "Bearer farmer-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parcelId\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.parcelId").value(2))
                .andExpect(jsonPath("$.irrigationNeeded").value(true))
                .andExpect(jsonPath("$.suggestedDurationMinutes").value(5))
                .andExpect(jsonPath("$.reason").value("Humidité sous le seuil validé."));
    }

    @Test
    void invalidRequestIsRejectedBeforeCallingService() throws Exception {
        when(jwtService.parse("farmer-token")).thenReturn(new AuthenticatedUser(7L, "farmer@example.test", "AGRICULTEUR"));
        mvc.perform(post("/api/irrigation/recommendations")
                        .header("Authorization", "Bearer farmer-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parcelId\":0}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(recommendationService);
    }

    @Test
    void detailRouteReturnsStoredDataWithoutGeneratingAgain() throws Exception {
        when(jwtService.parse("farmer-token")).thenReturn(new AuthenticatedUser(7L, "farmer@example.test", "AGRICULTEUR"));
        when(recommendationService.getDetails(10L, 7L, "Bearer farmer-token"))
                .thenReturn(new RecommendationResponse(10L, 1L, 2L, "Nord", false, null, null,
                        "Humidité suffisante.", RecommendationStatus.READY, Instant.parse("2030-01-01T12:00:00Z"),
                        null, null, null, null, null, null, null, null, null, null));

        mvc.perform(get("/api/irrigation/recommendations/10")
                        .header("Authorization", "Bearer farmer-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value("Humidité suffisante."));
        verify(recommendationService, never()).generate(any(), anyLong(), anyString());
    }

    @Test
    void detailRouteReportsMissingRecommendation() throws Exception {
        when(jwtService.parse("farmer-token")).thenReturn(new AuthenticatedUser(7L, "farmer@example.test", "AGRICULTEUR"));
        when(recommendationService.getDetails(999L, 7L, "Bearer farmer-token"))
                .thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        mvc.perform(get("/api/irrigation/recommendations/999")
                        .header("Authorization", "Bearer farmer-token"))
                .andExpect(status().isNotFound());
        verify(recommendationService, never()).generate(any(), anyLong(), anyString());
    }
}
