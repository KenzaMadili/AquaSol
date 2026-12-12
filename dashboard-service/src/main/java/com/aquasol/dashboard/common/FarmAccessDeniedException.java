package com.aquasol.dashboard.common;

/** Le farmId demande n appartient pas a l utilisateur (403). */
public class FarmAccessDeniedException extends RuntimeException {

    public FarmAccessDeniedException() {
        super("Cette exploitation n est pas accessible");
    }
}
