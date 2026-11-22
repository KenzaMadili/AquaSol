
package com.aquasol.irrigation.controller;

import com.aquasol.irrigation.dto.StartIrrigationRequest;
import com.aquasol.irrigation.dto.IrrigationStopResponseDTO;
import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.security.AuthenticatedUser;
import com.aquasol.irrigation.service.IrrigationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/irrigations")
public class IrrigationController {

    private final IrrigationService irrigationService;

    public IrrigationController(IrrigationService irrigationService) {
        this.irrigationService = irrigationService;
    }

    @PostMapping("/start")
    @ResponseStatus(HttpStatus.CREATED)
    public Irrigation startIrrigation(
            @Valid @RequestBody StartIrrigationRequest request,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader) {

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required."
            );
        }

        return irrigationService.startIrrigation(
                request.getFarmId(),
                request.getParcelId(),
                user.id(),
                authorizationHeader
        );
    }

    @PostMapping("/{irrigationId}/stop")
    public IrrigationStopResponseDTO stopIrrigation(
            @PathVariable Long irrigationId,
            @AuthenticationPrincipal AuthenticatedUser user) {

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required."
            );
        }

        Irrigation irrigation = irrigationService.stopIrrigation(
                irrigationId,
                user.id()
        );

        return new IrrigationStopResponseDTO(
                irrigation.getId(),
                irrigation.getStatus(),
                irrigation.getStoppedAt(),
                "Irrigation stopped successfully."
        );
    }
}