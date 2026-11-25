package com.aquasol.water.ingest;

/** Message incoherent ou incomplet : il est rejete (et non re-essaye en boucle). */
public class InvalidWaterMessageException extends RuntimeException {

    public InvalidWaterMessageException(String message) {
        super(message);
    }
}
