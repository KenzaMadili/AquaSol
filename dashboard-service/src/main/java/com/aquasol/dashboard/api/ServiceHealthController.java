package com.aquasol.dashboard.api;

import java.util.List;

import com.aquasol.dashboard.service.ServiceHealthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/services/health")
public class ServiceHealthController {
    private final ServiceHealthService service;

    public ServiceHealthController(ServiceHealthService service) { this.service = service; }

    @GetMapping
    public List<ServiceHealthDTO> health() { return service.snapshot(); }
}
