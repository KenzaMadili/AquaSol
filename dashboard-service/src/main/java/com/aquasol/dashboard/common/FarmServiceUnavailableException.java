package com.aquasol.dashboard.common;

/**
 * Le Farm Service ne repond pas : sans lui on ne sait pas quelle exploitation afficher (503).
 * C est la seule panne qui fait echouer tout le tableau de bord ; les autres donnent une section UNAVAILABLE.
 */
public class FarmServiceUnavailableException extends RuntimeException {

    public FarmServiceUnavailableException(int statusCode) {
        super("Farm Service indisponible (statut " + statusCode + ")");
    }
}
