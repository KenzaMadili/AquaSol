package com.aquasol.simulation.irrigation;

/**
 * Message envoye par l'irrigation-service quand une pompe d'irrigation demarre ou s'arrete.
 * Pour "irrigation.stopped", seul irrigationId est renseigne.
 */
public record IrrigationCommand(
        Long irrigationId,
        Long farmId,
        Long parcelId,
        Double flowLitersPerMinute) {
}
