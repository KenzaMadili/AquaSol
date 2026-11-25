package com.aquasol.water.api;

import java.time.Instant;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lecture seule (matrice de permissions : AGRICULTEUR et ADMIN peuvent consulter l'eau).
 * Le parametre tankId est facultatif : sans lui, on prend le reservoir de la mesure la plus recente.
 */
@RestController
@RequestMapping("/api/water")
public class WaterController {

    private final WaterQueryService service;

    public WaterController(WaterQueryService service) {
        this.service = service;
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
}
