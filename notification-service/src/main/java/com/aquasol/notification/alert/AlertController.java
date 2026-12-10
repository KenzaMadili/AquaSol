package com.aquasol.notification.alert;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Consultation seulement : les alertes sont creees par les evenements RabbitMQ, jamais par le Frontend.
 * Le marquage "lue" n est PAS dans ce ticket : s il est valide, il aura son propre endpoint.
 */
@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    public record StatusUpdateRequest(AlertStatus status) {}

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    /** Alertes des exploitations de l utilisateur, les plus recentes d abord. Filtres facultatifs. */
    @GetMapping
    public AlertPageResponse list(
            @RequestHeader("Authorization") String authorization,
            @RequestParam(required = false) AlertSeverity severity,
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) Long farmId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(authorization, severity, status, farmId, page, size);
    }

    /** AQUA-41 : detail d une alerte. 404 si inexistante, 403 si elle n est pas a l utilisateur. */
    @GetMapping("/{alertId}")
    public AlertDetailsResponseDTO details(
            @RequestHeader("Authorization") String authorization,
            @PathVariable long alertId) {
        return service.details(authorization, alertId);
    }

    @PatchMapping("/{alertId}/status")
    public AlertResponseDTO updateStatus(
            @RequestHeader("Authorization") String authorization,
            @PathVariable long alertId,
            @RequestBody StatusUpdateRequest request) {
        return service.updateStatus(authorization, alertId, request.status());
    }
}
