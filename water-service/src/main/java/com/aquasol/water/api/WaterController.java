package com.aquasol.water.api;

import java.time.Instant;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PostMapping;
import com.aquasol.water.consumption.IrrigationConsumptionQueryService;
import com.aquasol.water.consumption.IrrigationConsumptionResponse;

/**
 * Lecture seule (matrice de permissions : AGRICULTEUR et ADMIN peuvent consulter l'eau).
 * Le parametre tankId est facultatif : sans lui, on prend le reservoir de la mesure la plus recente.
 */
@RestController
@RequestMapping("/api/water")
public class WaterController {

    private final WaterQueryService service;
    private final IrrigationConsumptionQueryService irrigationConsumption;
    private final org.springframework.web.client.RestClient simulationClient;

    @org.springframework.beans.factory.annotation.Autowired
    public WaterController(WaterQueryService service, IrrigationConsumptionQueryService irrigationConsumption,
            @org.springframework.beans.factory.annotation.Value("${services.simulation.base-url:http://localhost:8087}") String simulationUrl) {
        this.service = service;
        this.irrigationConsumption = irrigationConsumption;
        this.simulationClient = org.springframework.web.client.RestClient.builder().baseUrl(simulationUrl).build();
    }

    public WaterController(WaterQueryService service, IrrigationConsumptionQueryService irrigationConsumption) {
        this.service = service;
        this.irrigationConsumption = irrigationConsumption;
        this.simulationClient = org.springframework.web.client.RestClient.builder()
                .baseUrl("http://localhost:8087").build();
    }

    /** AQUA-19 : niveau du reservoir */
    @GetMapping("/level")
    public WaterLevelResponse level(@RequestParam(required = false) String tankId) {
        return service.level(tankId);
    }

    /** AQUA-20 : eau disponible et consommation */
    @GetMapping("/availability")
    public WaterAvailabilityResponse availability(@RequestParam(required = false) String tankId) {
        return service.availability(tankId);
    }

    /** AQUA-21 : historique (from / to au format ISO-8601, ex. 2026-11-12T08:00:00Z) */
    @GetMapping("/history")
    public WaterHistoryResponse history(
            @RequestParam(required = false) String tankId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Integer limit) {
        return service.history(tankId, from, to, limit);
    }

    @GetMapping("/irrigation-consumption")
    public List<IrrigationConsumptionResponse> irrigationConsumption(@RequestParam Long farmId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return irrigationConsumption.forFarm(farmId, authorization);
    }

    @PostMapping("/pump/start")
    public org.springframework.http.ResponseEntity<com.aquasol.water.ingest.WaterMessage> startPump(
            @RequestParam(required = false) String tankId) {
        var response = simulationClient.post().uri("/api/simulation/water/pump/start")
                .retrieve().onStatus(org.springframework.http.HttpStatusCode::isError, (request, upstream) -> {
                    throw new org.springframework.web.server.ResponseStatusException(
                            upstream.getStatusCode(), "Simulation service rejected the pump command.");
                }).toEntity(com.aquasol.water.ingest.WaterMessage.class);
        return org.springframework.http.ResponseEntity.status(response.getStatusCode()).body(response.getBody());
    }

    @GetMapping("/pump/status")
    public java.util.Map<String, Object> pumpStatus() {
        return simulationClient.get().uri("/api/simulation/water/pump/status")
                .retrieve().body(new org.springframework.core.ParameterizedTypeReference<>() {});
    }

    @PostMapping("/pump/stop")
    public org.springframework.http.ResponseEntity<Void> stopPump() {
        var response = simulationClient.post().uri("/api/simulation/water/pump/stop")
                .retrieve().onStatus(org.springframework.http.HttpStatusCode::isError, (request, upstream) -> {
                    throw new org.springframework.web.server.ResponseStatusException(
                            upstream.getStatusCode(), "Simulation service rejected the pump command.");
                }).toBodilessEntity();
        return org.springframework.http.ResponseEntity.status(response.getStatusCode()).build();
    }
}
