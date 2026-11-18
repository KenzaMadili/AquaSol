
package com.aquasol.irrigation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PumpSimulator {

    private final boolean stopSuccess;

    public PumpSimulator(
            @Value("${simulation.pump.stop-success:true}")
            boolean stopSuccess) {
        this.stopSuccess = stopSuccess;
    }

    public boolean stopPump(Long irrigationId) {
        return stopSuccess;
    }
}