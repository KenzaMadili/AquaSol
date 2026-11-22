
package com.aquasol.irrigation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PumpSimulator {

    private final boolean startSuccess;
    private final boolean stopSuccess;

    public PumpSimulator(
            @Value("${simulation.pump.start-success:true}")
            boolean startSuccess,

            @Value("${simulation.pump.stop-success:true}")
            boolean stopSuccess) {

        this.startSuccess = startSuccess;
        this.stopSuccess = stopSuccess;
    }

    public boolean startPump(Long irrigationId) {
        return startSuccess;
    }

    public boolean stopPump(Long irrigationId) {
        return stopSuccess;
    }
}