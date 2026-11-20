package com.aquasol.notification.ingest;

/** Evenement incomplet ou incoherent : il est rejete vers la dead-letter queue. */
public class InvalidAlertEventException extends RuntimeException {

    public InvalidAlertEventException(String message) {
        super(message);
    }
}
