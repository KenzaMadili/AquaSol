package com.aquasol.dashboard.api;

import com.aquasol.dashboard.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Une seule API pour le tableau de bord : le frontend n appelle pas chaque microservice. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    /**
     * Synthese de l exploitation de l utilisateur connecte. farmId est facultatif et n est accepte que s il fait
     * partie des exploitations de l utilisateur (jamais de confiance a un identifiant fourni librement).
     * Sans farmId : l exploitation de plus petit identifiant.
     */
    @GetMapping
    public DashboardResponseDTO dashboard(
            @RequestHeader("Authorization") String authorization,
            @RequestParam(required = false) Long farmId) {
        return service.build(authorization, farmId);
    }
}
