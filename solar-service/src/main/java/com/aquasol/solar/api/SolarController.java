package com.aquasol.solar.api;

import com.aquasol.solar.dto.CreateSolarInstallationRequest;
import com.aquasol.solar.dto.SolarAvailabilityResponseDTO;
import com.aquasol.solar.dto.SolarHistoryResponseDTO;
import com.aquasol.solar.dto.SolarFarmAvailabilityResponseDTO;
import com.aquasol.solar.dto.SolarInstallationResponseDTO;
import com.aquasol.solar.dto.SolarLatestMeasurementResponseDTO;
import com.aquasol.solar.dto.SolarProductionResponseDTO;
import com.aquasol.solar.installation.SolarInstallationRegistrationService;
import com.aquasol.solar.measurement.MeasurementType;
import com.aquasol.solar.measurement.SolarMeasurementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/solar")
public class SolarController {

    private final SolarMeasurementService service;
    private final SolarInstallationRegistrationService registrationService;

    public SolarController(
            SolarMeasurementService service,
            SolarInstallationRegistrationService registrationService) {
        this.service = service;
        this.registrationService = registrationService;
    }

    @PostMapping("/installations")
    @Operation(summary = "Register a solar installation",
            security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<SolarInstallationResponseDTO> registerInstallation(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @Valid @RequestBody CreateSolarInstallationRequest request) {

        SolarInstallationResponseDTO response =
                registrationService.register(authorization, request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/installations")
    @Operation(summary = "List known solar installations",
            security = @SecurityRequirement(name = "bearerAuth"))
    public List<SolarInstallationResponseDTO> installations(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return service.installations(authorization);
    }

    @GetMapping("/installations/{installationId}/production")
    @Operation(summary = "Latest solar power and interval energy",
            security = @SecurityRequirement(name = "bearerAuth"))
    public SolarProductionResponseDTO production(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable String installationId) {
        return service.production(authorization, installationId);
    }

    @GetMapping("/farms/{farmId}/availability")
    @Operation(summary = "Farm-level solar production and freshness for irrigation and monitoring",
            security = @SecurityRequirement(name = "bearerAuth"))
    public SolarFarmAvailabilityResponseDTO farmAvailability(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable Long farmId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return service.farmAvailability(authorization, farmId, from, to);
    }

    @GetMapping("/installations/{installationId}/measurements/latest")
    @Operation(summary = "Latest solar measurement",
            security = @SecurityRequirement(name = "bearerAuth"))
    public SolarLatestMeasurementResponseDTO latest(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable String installationId) {
        return service.latest(authorization, installationId);
    }

    @GetMapping("/installations/{installationId}/availability")
    @Operation(summary = "Produced energy and availability calculation status",
            security = @SecurityRequirement(name = "bearerAuth"))
    public SolarAvailabilityResponseDTO availability(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable String installationId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return service.availability(authorization, installationId, from, to);
    }

    @GetMapping("/installations/{installationId}/history")
    @Operation(summary = "Paginated solar measurement history",
            security = @SecurityRequirement(name = "bearerAuth"))
    public SolarHistoryResponseDTO history(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable String installationId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(defaultValue = "measuredAt,asc") String sort,
            @RequestParam(required = false) MeasurementType type) {
        return service.history(authorization, installationId, from, to, page, size, sort, type);
    }
}