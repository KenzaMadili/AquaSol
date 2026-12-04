package com.aquasol.simulation.irrigation;

/**
 * Message envoye par l'irrigation-service quand une pompe d'irrigation demarre ou s'arrete.
 * Pour "irrigation.stopped", seul irrigationId est renseigne.
 * soilGainPercentPerHour : remontee d'humidite de la parcelle pendant l'arrosage, calculee par l'irrigation-service
 * d'apres la surface et la culture (null = vitesse par defaut du simulateur).
 */
public record IrrigationCommand(
        Long irrigationId,
        Long farmId,
        Long parcelId,
        Double flowLitersPerMinute,
        Double soilGainPercentPerHour) {

    /** Message sans vitesse de remontee : le simulateur utilise sa vitesse par defaut. */
    public IrrigationCommand(Long irrigationId, Long farmId, Long parcelId, Double flowLitersPerMinute) {
        this(irrigationId, farmId, parcelId, flowLitersPerMinute, null);
    }
}
