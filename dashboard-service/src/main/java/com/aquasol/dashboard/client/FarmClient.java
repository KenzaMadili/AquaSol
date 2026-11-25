package com.aquasol.dashboard.client;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Farm Service : les exploitations de l utilisateur (son JWT) et leurs parcelles. */
@Component
public class FarmClient {

    private final ServiceCaller caller;

    public FarmClient(@Value("${dashboard.services.farm.base-url}") String baseUrl,
                      @Value("${dashboard.http.connect-timeout-ms}") int connectTimeoutMs,
                      @Value("${dashboard.http.read-timeout-ms}") int readTimeoutMs) {
        this.caller = new ServiceCaller(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    /** Le Farm Service ne renvoie que les exploitations de l utilisateur du token. */
    public List<FarmDTO> farms(String authorization) {
        FarmDTO[] farms = caller.get("/api/farms", authorization, FarmDTO[].class);
        return farms == null ? List.of() : List.of(farms);
    }

    public List<ParcelDTO> parcels(String authorization, long farmId) {
        ParcelDTO[] parcels = caller.get("/api/farms/{farmId}/parcels", authorization, ParcelDTO[].class, farmId);
        return parcels == null ? List.of() : List.of(parcels);
    }
}
