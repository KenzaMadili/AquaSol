package com.aquasol.water.api;

/** Aucune mesure disponible (le Simulation Service n'a encore rien publie, ou reservoir inconnu). */
public class NoWaterDataException extends RuntimeException {

    public NoWaterDataException(String message) {
        super(message);
    }
}
