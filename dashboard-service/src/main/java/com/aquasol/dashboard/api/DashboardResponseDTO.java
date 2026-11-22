package com.aquasol.dashboard.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Reponse unique du tableau de bord. farmSummary est toujours present (c est l exploitation de l utilisateur) ;
 * chaque autre section porte son propre statut. dataAvailability resume ces statuts en un coup d oeil.
 */
public record DashboardResponseDTO(
        Instant generatedAt,
        FarmSummaryDTO farmSummary,
        Section<WaterSummaryDTO> waterSummary,
        Section<SolarSummaryDTO> solarSummary,
        Section<WeatherSummaryDTO> weatherSummary,
        Section<IrrigationSummaryDTO> irrigationSummary,
        Section<List<AlertSummaryDTO>> recentAlerts,
        Map<String, DataStatus> dataAvailability) {
}
