package com.aquasol.simulation.irrigation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Irrigations en cours, connues grace aux messages de l'irrigation-service.
 * Le simulateur d'eau y lit le debit a retirer de la cuve, celui du sol les parcelles arrosees.
 */
@Component
public class ActiveIrrigations {

    private final Map<Long, IrrigationCommand> running = new ConcurrentHashMap<>();

    public void start(IrrigationCommand command) {
        if (command == null || command.irrigationId() == null || command.parcelId() == null
                || command.flowLitersPerMinute() == null || !(command.flowLitersPerMinute() > 0)) {
            throw new IllegalArgumentException("Invalid irrigation start: " + command);
        }
        running.put(command.irrigationId(), command);
    }

    public void stop(Long irrigationId) {
        if (irrigationId != null) {
            running.remove(irrigationId);
        }
    }

    /** Debit total retire de la cuve par les irrigations en cours, en litres par heure. */
    public double totalFlowLitersPerHour() {
        return running.values().stream().mapToDouble(command -> command.flowLitersPerMinute() * 60.0).sum();
    }

    public boolean isIrrigating(Long parcelId) {
        return parcelId != null && running.values().stream().anyMatch(command -> parcelId.equals(command.parcelId()));
    }

    /**
     * Remontee d'humidite de la parcelle (points/h) : somme des vitesses des arrosages en cours sur elle,
     * ou null si aucun arrosage n'en fournit (le simulateur garde alors sa vitesse par defaut).
     */
    public Double soilGainFor(Long parcelId) {
        if (parcelId == null) {
            return null;
        }
        double[] gains = running.values().stream()
                .filter(command -> parcelId.equals(command.parcelId()))
                .map(IrrigationCommand::soilGainPercentPerHour)
                .filter(gain -> gain != null && gain > 0 && Double.isFinite(gain))
                .mapToDouble(Double::doubleValue)
                .toArray();
        return gains.length == 0 ? null : java.util.Arrays.stream(gains).sum();
    }

    /** Parcelles en cours d'irrigation. */
    public java.util.Set<Long> parcelIds() {
        return running.values().stream().map(IrrigationCommand::parcelId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public int count() {
        return running.size();
    }
}
