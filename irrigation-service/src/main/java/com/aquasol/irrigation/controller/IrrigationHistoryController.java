package com.aquasol.irrigation.controller;

import com.aquasol.irrigation.dto.IrrigationHistoryResponseDTO;
import com.aquasol.irrigation.security.AuthenticatedUser;
import com.aquasol.irrigation.service.IrrigationHistoryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/irrigation/history")
public class IrrigationHistoryController {

    private final IrrigationHistoryService historyService;

    public IrrigationHistoryController(IrrigationHistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    public IrrigationHistoryResponseDTO getHistory(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) Long farmId,
            @RequestParam(required = false) Long parcelId,
            @RequestParam(required = false) Long pumpId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return historyService.getHistory(
                user.id(), farmId, parcelId, pumpId, from, to, status, page, size
        );
    }
}