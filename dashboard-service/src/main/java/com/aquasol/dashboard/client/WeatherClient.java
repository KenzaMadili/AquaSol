package com.aquasol.dashboard.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Weather Service : meteo actuelle d une exploitation (il verifie lui-meme qu elle appartient a l utilisateur). */
@Component
public class WeatherClient {

    private final ServiceCaller caller;

    public WeatherClient(@Value("${dashboard.services.weather.base-url}") String baseUrl,
                         @Value("${dashboard.http.connect-timeout-ms}") int connectTimeoutMs,
                         @Value("${dashboard.http.read-timeout-ms}") int readTimeoutMs) {
        this.caller = new ServiceCaller(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    public WeatherCurrentDTO current(String authorization, long farmId) {
        return caller.get("/api/weather/current?farmId={farmId}", authorization, WeatherCurrentDTO.class, farmId);
    }
}
