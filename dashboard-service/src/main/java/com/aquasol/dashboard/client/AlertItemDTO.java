package com.aquasol.dashboard.client;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Une alerte, telle que la renvoie GET /api/alerts du Notification Service. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertItemDTO(Long id, String alertType, String severity, String message, Instant createdAt, String status) {
}
