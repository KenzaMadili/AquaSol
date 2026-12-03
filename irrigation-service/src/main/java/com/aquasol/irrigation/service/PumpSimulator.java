package com.aquasol.irrigation.service;

import com.aquasol.irrigation.repository.IrrigationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Commande de la pompe d'irrigation (simulee).
 *
 * Toutes les irrigations passent par ici : manuelles, programmees et arretees a la fin de leur duree.
 * Quand la commande reussit, la pompe previent le simulation-service par RabbitMQ
 * (irrigation.started / irrigation.stopped) : la cuve baisse du debit de la pompe et l'humidite
 * de la parcelle remonte tant que l'irrigation tourne.
 */
@Component
public class PumpSimulator {
    private final boolean startSuccess;
    private final boolean stopSuccess;

    private IrrigationWaterEventPublisher events;
    private IrrigationRepository irrigations;

    @Value("${alerts.irrigation.pump-flow-liters-per-minute:10}")
    private double flowLitersPerMinute = 10;

    public PumpSimulator(
            @Value("${simulation.pump.start-success:true}")
            boolean startSuccess,
            @Value("${simulation.pump.stop-success:true}")
            boolean stopSuccess) {
        this.startSuccess = startSuccess;
        this.stopSuccess = stopSuccess;
    }

    @Autowired(required = false)
    public void setEvents(IrrigationWaterEventPublisher events) { this.events = events; }

    @Autowired(required = false)
    public void setIrrigations(IrrigationRepository irrigations) { this.irrigations = irrigations; }

    public boolean startPump(Long irrigationId) {
        if (startSuccess && events != null && irrigations != null && irrigationId != null) {
            irrigations.findById(irrigationId)
                    .ifPresent(irrigation -> events.publishPumpStarted(irrigation, flowLitersPerMinute));
        }
        return startSuccess;
    }

    public boolean stopPump(Long irrigationId) {
        if (stopSuccess && events != null && irrigationId != null) {
            events.publishPumpStopped(irrigationId);
        }
        return stopSuccess;
    }
}
