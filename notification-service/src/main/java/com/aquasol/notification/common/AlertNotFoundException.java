package com.aquasol.notification.common;

/** L alerte demandee n existe pas (404). */
public class AlertNotFoundException extends RuntimeException {

    public AlertNotFoundException(long alertId) {
        super("Alerte introuvable : " + alertId);
    }
}
