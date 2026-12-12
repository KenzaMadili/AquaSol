package com.aquasol.dashboard.client;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Water Service : niveau du reservoir, eau disponible et consommation. */
@Component
public class WaterClient {

    private final ServiceCaller caller;

    public WaterClient(@Value("${dashboard.services.water.base-url}") String baseUrl,
                       @Value("${dashboard.http.connect-timeout-ms}") int connectTimeoutMs,
                       @Value("${dashboard.http.read-timeout-ms}") int readTimeoutMs) {
        this.caller = new ServiceCaller(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    public WaterLevelDTO level(String authorization) {
        return caller.get("/api/water/level", authorization, WaterLevelDTO.class);
    }

    public WaterAvailabilityDTO availability(String authorization) {
        return caller.get("/api/water/availability", authorization, WaterAvailabilityDTO.class);
    }

    /** Cuves rattachees a la ferme (le Water Service verifie que la ferme appartient a l'utilisateur). */
    public List<WaterReservoirDTO> reservoirs(String authorization, long farmId) {
        WaterReservoirDTO[] reservoirs = caller.get("/api/water/reservoirs?farmId={farmId}", authorization,
                WaterReservoirDTO[].class, farmId);
        return reservoirs == null ? List.of() : List.of(reservoirs);
    }

    /** Niveau d'une cuve precise (celle de la ferme). */
    public WaterLevelDTO level(String authorization, String tankId) {
        return caller.get("/api/water/level?tankId={tankId}", authorization, WaterLevelDTO.class, tankId);
    }

    public WaterAvailabilityDTO availability(String authorization, String tankId) {
        return caller.get("/api/water/availability?tankId={tankId}", authorization, WaterAvailabilityDTO.class, tankId);
    }
}
