package com.aquasol.dashboard.client;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Une parcelle, telle que la renvoie GET /api/farms/{id}/parcels. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ParcelDTO(Long id, String name, BigDecimal areaHectares) {
}
