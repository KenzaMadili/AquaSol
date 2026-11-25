
package com.aquasol.irrigation.controller;

import com.aquasol.irrigation.dto.PumpStatusResponseDTO;
import com.aquasol.irrigation.security.AuthenticatedUser;
import com.aquasol.irrigation.service.PumpStatusService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation/pumps")
public class PumpController {

    private final PumpStatusService pumpStatusService;

    public PumpController(PumpStatusService pumpStatusService) {
        this.pumpStatusService = pumpStatusService;
    }

    /**
     * Returns the current status of a pump.
     */
    @GetMapping("/{pumpId}/status")
    public PumpStatusResponseDTO getPumpStatus(
            @PathVariable Long pumpId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required."
            );
        }

        return pumpStatusService.getPumpStatus(
                pumpId,
                user.id()
        );
    }

    /**
     * Returns all registered pumps belonging to a farm
     * owned by the authenticated user.
     */
    @GetMapping
    public List<PumpStatusResponseDTO> getPumpsByFarm(
            @RequestParam Long farmId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required."
            );
        }

        return pumpStatusService.getPumpsByFarm(
                farmId,
                user.id()
        );
    }
}