package com.aquasol.dashboard.api;

import java.math.BigDecimal;
import java.util.List;

/** L exploitation affichee. Les parcelles ont leur propre statut : une panne de parcelles n efface pas l exploitation. */
public record FarmSummaryDTO(
        Long id,
        String name,
        String location,
        BigDecimal areaHectares,
        Section<List<ParcelSummaryDTO>> parcels) {
}
