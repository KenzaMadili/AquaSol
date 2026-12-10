package com.aquasol.dashboard.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Lecture de l'historique irrigations/schedules pour les indicateurs du dashboard. */
@Component
public class IrrigationClient {

    private final ServiceCaller caller;

    public IrrigationClient(@Value("${dashboard.services.irrigation.base-url}") String baseUrl,
                            @Value("${dashboard.http.connect-timeout-ms}") int connectTimeoutMs,
                            @Value("${dashboard.http.read-timeout-ms}") int readTimeoutMs) {
        this.caller = new ServiceCaller(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    public IrrigationHistoryPageDTO history(String authorization, long farmId, String status, int page, int size) {
        return caller.get("/api/irrigation/history?farmId={farmId}&status={status}&page={page}&size={size}",
                authorization, IrrigationHistoryPageDTO.class, farmId, status, page, size);
    }

    public IrrigationHistoryPageDTO recent(String authorization, long farmId, int page, int size) {
        return caller.get("/api/irrigation/history?farmId={farmId}&page={page}&size={size}",
                authorization, IrrigationHistoryPageDTO.class, farmId, page, size);
    }
}
