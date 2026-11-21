package com.aquasol.solar.api;

import com.aquasol.solar.dto.SolarAvailabilityResponseDTO;
import com.aquasol.solar.dto.SolarHistoryResponseDTO;
import com.aquasol.solar.dto.SolarLatestMeasurementResponseDTO;
import com.aquasol.solar.dto.SolarProductionResponseDTO;
import com.aquasol.solar.measurement.SolarMeasurementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/solar/installations/{installationId}")
public class SolarController {
    private final SolarMeasurementService service;
    public SolarController(SolarMeasurementService service) { this.service = service; }

    @GetMapping("/production")
    @Operation(summary = "Latest solar power and interval energy", security = @SecurityRequirement(name = "bearerAuth"))
    public SolarProductionResponseDTO production(@PathVariable String installationId) {
        return service.production(installationId);
    }

    @GetMapping("/measurements/latest")
    @Operation(summary = "Latest solar measurement", security = @SecurityRequirement(name = "bearerAuth"))
    public SolarLatestMeasurementResponseDTO latest(@PathVariable String installationId) {
        return service.latest(installationId);
    }

    @GetMapping("/availability")
    @Operation(summary = "Produced energy and availability calculation status", security = @SecurityRequirement(name = "bearerAuth"))
    public SolarAvailabilityResponseDTO availability(
            @PathVariable String installationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return service.availability(installationId, from, to);
    }

    @GetMapping("/history")
    @Operation(summary = "Paginated solar measurement history", security = @SecurityRequirement(name = "bearerAuth"))
    public SolarHistoryResponseDTO history(
            @PathVariable String installationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(defaultValue = "measuredAt,asc") String sort) {
        return service.history(installationId, from, to, page, size, sort);
    }
}
