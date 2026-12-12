package com.aquasol.irrigation.soil;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/irrigation/soil?farmId= : humidite de chaque parcelle de la ferme (agriculteur proprietaire). */
@RestController
@RequestMapping("/api/irrigation/soil")
public class SoilController {

    private final SoilService service;

    public SoilController(SoilService service) {
        this.service = service;
    }

    @GetMapping
    public List<SoilParcelResponse> forFarm(@RequestParam Long farmId,
                                            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return service.forFarm(farmId, authorization);
    }
}
