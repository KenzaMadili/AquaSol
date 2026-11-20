package com.aquasol.notification.alert;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consultation seulement : les alertes sont creees par les evenements RabbitMQ, jamais par le Frontend.
 * (Le detail d une alerte, GET /api/alerts/{id}, est l objet d AQUA-41.)
 */
@RestController
@RequestMapping("/api/alerts")
public class AlertController {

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
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(authorization, severity, status, page, size);
    }
}
