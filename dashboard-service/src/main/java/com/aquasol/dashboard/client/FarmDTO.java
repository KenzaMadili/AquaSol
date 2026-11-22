package com.aquasol.dashboard.client;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Une exploitation, telle que la renvoie GET /api/farms du Farm Service. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FarmDTO(Long id, String name, String location, BigDecimal areaHectares) {
}
