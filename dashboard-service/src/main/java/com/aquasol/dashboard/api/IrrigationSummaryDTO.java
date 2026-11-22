package com.aquasol.dashboard.api;

import java.time.Instant;

/** Irrigation (contrat reserve : le service d irrigation n est pas encore dans develop, la section est UNAVAILABLE). */
public record IrrigationSummaryDTO(String pumpStatus, Instant lastIrrigationAt) {
}
