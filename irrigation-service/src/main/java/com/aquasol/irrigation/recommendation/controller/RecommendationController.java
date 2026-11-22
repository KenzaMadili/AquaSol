package com.aquasol.irrigation.recommendation.controller;

import com.aquasol.irrigation.recommendation.dto.*;
import com.aquasol.irrigation.recommendation.service.RecommendationService;
import com.aquasol.irrigation.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation/recommendations")
public class RecommendationController {
    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Generate and persist an irrigation recommendation",
            security = @SecurityRequirement(name = "bearerAuth"))
    public RecommendationResponse generate(
            @Valid @RequestBody GenerateRecommendationRequest request,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return recommendationService.generate(request, requireUser(user), authorization);
    }

    @GetMapping
    @Operation(summary = "List the authenticated user's irrigation recommendations",
            security = @SecurityRequirement(name = "bearerAuth"))
    public List<RecommendationResponse> list(
            @RequestParam(required = false) Long parcelId,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return recommendationService.list(parcelId, requireUser(user), authorization);
    }

    @GetMapping("/{recommendationId}")
    @Operation(summary = "View a saved recommendation and its input snapshot",
            security = @SecurityRequirement(name = "bearerAuth"))
    public RecommendationResponse details(
            @PathVariable Long recommendationId,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return recommendationService.getDetails(recommendationId, requireUser(user), authorization);
    }

    @PostMapping("/{recommendationId}/apply")
    @Operation(summary = "Apply a recommendation after explicit user confirmation",
            security = @SecurityRequirement(name = "bearerAuth"))
    public ApplyRecommendationResponse apply(
            @PathVariable Long recommendationId,
            @Valid @RequestBody ApplyRecommendationRequest request,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return recommendationService.apply(recommendationId, request, requireUser(user), authorization);
    }

    private static Long requireUser(AuthenticatedUser user) {
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise.");
        return user.id();
    }
}
