
package com.aquasol.irrigation.controller;

import com.aquasol.irrigation.dto.ScheduleIrrigationRequestDTO;
import com.aquasol.irrigation.dto.ScheduledIrrigationResponseDTO;
import com.aquasol.irrigation.entity.IrrigationSchedule;
import com.aquasol.irrigation.security.AuthenticatedUser;
import com.aquasol.irrigation.service.IrrigationScheduleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/irrigations/schedules")
public class IrrigationScheduleController {

    private final IrrigationScheduleService scheduleService;

    public IrrigationScheduleController(
            IrrigationScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduledIrrigationResponseDTO createSchedule(
            @Valid @RequestBody ScheduleIrrigationRequestDTO request,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader) {

        requireAuthenticatedUser(user);

        IrrigationSchedule schedule = scheduleService.createSchedule(
                request,
                user.id(),
                authorizationHeader
        );

        return toResponse(
                schedule,
                "Irrigation scheduled successfully."
        );
    }

    @GetMapping("/{id}")
    public ScheduledIrrigationResponseDTO getSchedule(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user) {

        requireAuthenticatedUser(user);

        return toResponse(
                scheduleService.getSchedule(id, user.id()),
                "Irrigation schedule retrieved successfully."
        );
    }

    @GetMapping
    public List<ScheduledIrrigationResponseDTO> getSchedulesByParcel(
            @RequestParam Long parcelId,
            @AuthenticationPrincipal AuthenticatedUser user) {

        requireAuthenticatedUser(user);

        return scheduleService.getSchedulesByParcel(
                        parcelId,
                        user.id()
                )
                .stream()
                .map(schedule -> toResponse(
                        schedule,
                        "Irrigation schedule retrieved successfully."
                ))
                .toList();
    }

    @PatchMapping("/{id}/cancel")
    public ScheduledIrrigationResponseDTO cancelSchedule(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user) {

        requireAuthenticatedUser(user);

        IrrigationSchedule schedule =
                scheduleService.cancelSchedule(id, user.id());

        return toResponse(
                schedule,
                "Irrigation schedule cancelled successfully."
        );
    }

    private void requireAuthenticatedUser(AuthenticatedUser user) {

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required."
            );
        }
    }

    private ScheduledIrrigationResponseDTO toResponse(
            IrrigationSchedule schedule,
            String message) {

        return new ScheduledIrrigationResponseDTO(
                schedule.getId(),
                schedule.getParcelId(),
                schedule.getScheduledAt(),
                schedule.getDurationMinutes(),
                schedule.getStatus(),
                schedule.getCreatedAt(),
                message
        );
    }
}