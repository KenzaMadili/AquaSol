package com.aquasol.water.api;

import java.time.Instant;
import java.util.List;

/**
 * AQUA-21 : historique des niveaux et de la consommation (ordre chronologique).
 * Si la periode contient plus de mesures que {@code limit}, les points renvoyes sont repartis
 * regulierement sur toute la periode (premier et dernier inclus) : {@code sampled} vaut alors true
 * et {@code totalInPeriod} donne le nombre reel de mesures de la periode.
 */
public record WaterHistoryResponse(
        String tankId,
        Instant from,
        Instant to,
        int count,
        long totalInPeriod,
        boolean sampled,
        List<WaterPoint> points) {
}
