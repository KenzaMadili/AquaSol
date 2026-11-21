package com.aquasol.notification.common;

/** Parametre de requete incorrect (400). */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
