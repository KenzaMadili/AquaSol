package com.aquasol.notification.alert;

/** Types d alertes acceptes. Un type inconnu dans un evenement est rejete (dead-letter). */
public enum AlertType {
    WATER_LEVEL_CRITICAL,
    ABNORMAL_CONSUMPTION,
    PUMP_ANOMALY,
    WEATHER_EVENT
}
