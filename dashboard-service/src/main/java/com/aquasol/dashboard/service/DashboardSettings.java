package com.aquasol.dashboard.service;

/**
 * Reglages de l agregation (voir application.yml).
 *
 * @param sectionTimeoutMs   delai maximal d une section, file d attente comprise
 * @param alertsLimit        nombre d alertes recentes demandees
 */
public record DashboardSettings(
        int sectionTimeoutMs,
        int staleWaterMinutes,
        int staleSolarMinutes,
        int staleWeatherMinutes,
        int alertsLimit) {

    /** Compatibilite source avec les anciens tests/configurations qui fournissaient une installation fixe. */
    @Deprecated
    public DashboardSettings(int sectionTimeoutMs, int staleWaterMinutes, int staleSolarMinutes,
                             int staleWeatherMinutes, String ignoredSolarInstallationId, int alertsLimit) {
        this(sectionTimeoutMs, staleWaterMinutes, staleSolarMinutes, staleWeatherMinutes, alertsLimit);
    }
}
