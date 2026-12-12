package com.aquasol.water.reservoir;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/water/reservoirs")
public class WaterReservoirController {
    private final WaterReservoirService service;

    public WaterReservoirController(WaterReservoirService service) {
        this.service = service;
    }

    /** Les réservoirs d'une ferme sont retournés après vérification de l'accès à cette ferme. */
    @GetMapping
    public List<WaterReservoirResponse> findForFarm(
            @RequestParam Long farmId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return service.findForFarm(farmId, authorization);
    }

    @PutMapping("/{tankId}/association")
    @ResponseStatus(HttpStatus.OK)
    public WaterReservoirResponse associate(
            @PathVariable String tankId,
            @Valid @RequestBody AssociateReservoirRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return service.associate(tankId, request.farmId(), authorization);
    }

    @PutMapping("/{tankId}/configuration")
    public WaterReservoirResponse configure(
            @PathVariable String tankId,
            @Valid @RequestBody ConfigureReservoirRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return service.configure(tankId, request.capacityLiters(), request.safetyReserveLiters(), authorization);
    }
}
