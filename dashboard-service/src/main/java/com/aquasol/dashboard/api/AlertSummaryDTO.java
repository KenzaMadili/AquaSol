package com.aquasol.dashboard.api;

import java.time.Instant;

public record AlertSummaryDTO(Long id, String alertType, String severity, String message, Instant createdAt,
                              String status) {
}
