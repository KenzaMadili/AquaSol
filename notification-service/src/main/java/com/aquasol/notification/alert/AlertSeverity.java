package com.aquasol.notification.alert;

/** Gravite, decidee par le service producteur qui connait ses seuils : INFO < WARNING < CRITICAL. */
public enum AlertSeverity {
    INFO,
    MEDIUM,
    HIGH,
    WARNING,
    CRITICAL
}
