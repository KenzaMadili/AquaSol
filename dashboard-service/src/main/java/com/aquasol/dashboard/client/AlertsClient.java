package com.aquasol.dashboard.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Notification Service : alertes recentes (il ne renvoie que celles des exploitations de l utilisateur). */
@Component
public class AlertsClient {

    private final ServiceCaller caller;

    public AlertsClient(@Value("${dashboard.services.notification.base-url}") String baseUrl,
                        @Value("${dashboard.http.connect-timeout-ms}") int connectTimeoutMs,
                        @Value("${dashboard.http.read-timeout-ms}") int readTimeoutMs) {
        this.caller = new ServiceCaller(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    /** Les plus recentes d abord (tri par defaut du Notification Service). */
    public AlertPageDTO recent(String authorization, long farmId, int limit) {
        return caller.get("/api/alerts?farmId={farmId}&size={size}", authorization,
                AlertPageDTO.class, farmId, limit);
    }
}
