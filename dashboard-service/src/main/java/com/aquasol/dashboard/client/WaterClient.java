package com.aquasol.dashboard.client;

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
}
