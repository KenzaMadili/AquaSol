package com.aquasol.dashboard.config;

import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.aquasol.dashboard.service.DashboardSettings;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DashboardConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /** Threads qui interrogent les services en parallele (jamais d appel dans un appel : pas de blocage possible). */
    @Bean(destroyMethod = "shutdown")
    public ExecutorService dashboardExecutor(@Value("${dashboard.executor.threads:16}") int threads) {
        return Executors.newFixedThreadPool(threads, runnable -> {
            Thread thread = new Thread(runnable, "dashboard-call");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Bean
    public DashboardSettings dashboardSettings(
            @Value("${dashboard.section-timeout-ms}") int sectionTimeoutMs,
            @Value("${dashboard.stale-after-minutes.water}") int staleWater,
            @Value("${dashboard.stale-after-minutes.solar}") int staleSolar,
            @Value("${dashboard.stale-after-minutes.weather}") int staleWeather,
            @Value("${dashboard.solar.installation-id:}") String solarInstallationId,
            @Value("${dashboard.alerts.limit}") int alertsLimit) {
        return new DashboardSettings(sectionTimeoutMs, staleWater, staleSolar, staleWeather,
                solarInstallationId == null ? "" : solarInstallationId.trim(), alertsLimit);
    }
}
