package com.aquasol.irrigation.soil;

import java.time.Instant;

/**
 * Humidite du sol d'une parcelle de l'agriculteur.
 * status : DRY (sous le seuil), OK, NO_DATA (pas encore de mesure) ou NO_THRESHOLD (seuil non configure).
 */
public record SoilParcelResponse(
        Long parcelId,
        String parcelName,
        Double moisturePercent,
        Instant measuredAt,
        Double thresholdPercent,
        String status) {
}
