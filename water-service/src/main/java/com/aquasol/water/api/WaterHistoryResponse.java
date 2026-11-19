package com.aquasol.water.api;

import java.time.Instant;
import java.util.List;

/** AQUA-21 : historique des niveaux et de la consommation (ordre chronologique). */
public record WaterHistoryResponse(
        String tankId,
        Instant from,
        Instant to,
        int count,
        List<WaterPoint> points) {
}
