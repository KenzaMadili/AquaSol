package com.aquasol.dashboard.service;

/**
 * Reglages de l agregation (voir application.yml).
 *
 * @param sectionTimeoutMs   delai maximal d une section, file d attente comprise
 * @param solarInstallationId installation solaire a afficher (vide = non configuree)
 * @param alertsLimit        nombre d alertes recentes demandees
 */
public record DashboardSettings(
        int sectionTimeoutMs,
        int staleWaterMinutes,
        int staleSolarMinutes,
        int staleWeatherMinutes,
        String solarInstallationId,
        int alertsLimit) {
}
