package com.aquasol.dashboard.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Solar Service : production solaire d une installation. */
@Component
public class SolarClient {

    private final ServiceCaller caller;

    public SolarClient(@Value("${dashboard.services.solar.base-url}") String baseUrl,
                       @Value("${dashboard.http.connect-timeout-ms}") int connectTimeoutMs,
                       @Value("${dashboard.http.read-timeout-ms}") int readTimeoutMs) {
        this.caller = new ServiceCaller(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    public SolarProductionDTO production(String authorization, String installationId) {
        return caller.get("/api/solar/installations/{installationId}/production", authorization,
                SolarProductionDTO.class, installationId);
    }
}
