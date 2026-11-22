package com.aquasol.dashboard.api;

/** Eau : niveau du reservoir + disponibilite (les deux derniers champs sont nuls si la disponibilite manque). */
public record WaterSummaryDTO(
        String tankId,
        Double levelPercent,
        Double levelLiters,
        Double capacityLiters,
        Double criticalLevelPercent,
        Boolean belowCriticalLevel,
        Double availableLiters,
        Double consumptionLitersPerHour) {
}
