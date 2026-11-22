package com.aquasol.dashboard.client;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Page d alertes renvoyee par GET /api/alerts. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertPageDTO(List<AlertItemDTO> items, long totalElements) {
}
