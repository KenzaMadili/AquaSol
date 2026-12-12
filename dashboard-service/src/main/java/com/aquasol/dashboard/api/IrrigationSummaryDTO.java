package com.aquasol.dashboard.api;

import java.time.LocalDateTime;
import java.util.List;

/** Indicateurs utiles en un coup d'oeil et quelques operations recentes de la ferme. */
public record IrrigationSummaryDTO(
        Long runningCount,
        Long scheduledCount,
        List<IrrigationOperationSummaryDTO> recentOperations) {
}
