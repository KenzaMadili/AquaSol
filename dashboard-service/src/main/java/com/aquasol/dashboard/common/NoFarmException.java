package com.aquasol.dashboard.common;

/** L utilisateur n a aucune exploitation : il n y a rien a afficher (404). */
public class NoFarmException extends RuntimeException {

    public NoFarmException() {
        super("Aucune exploitation pour cet utilisateur");
    }
}
