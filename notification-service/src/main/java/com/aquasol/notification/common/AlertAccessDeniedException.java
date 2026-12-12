package com.aquasol.notification.common;

/** L alerte existe mais appartient a une exploitation qui n est pas celle de l utilisateur (403). */
public class AlertAccessDeniedException extends RuntimeException {

    public AlertAccessDeniedException() {
        super("Acces refuse a cette alerte");
    }
}
