package com.aquasol.weather.provider;

import com.aquasol.weather.config.WeatherProviderProperties;
import com.aquasol.weather.exception.WeatherRateLimitException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/** Per-instance daily circuit to keep one service instance inside its configured provider budget. */
@Component
public class WeatherCallRateLimiter {
    private final WeatherProviderProperties properties;
    private final Clock clock;
    private LocalDate windowDate;
    private int calls;

    @Autowired
    public WeatherCallRateLimiter(WeatherProviderProperties properties) {
        this(properties, Clock.systemUTC());
    }

    WeatherCallRateLimiter(WeatherProviderProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.windowDate = LocalDate.now(clock);
    }

    public synchronized void reserveCall() {
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(windowDate)) {
            windowDate = today;
            calls = 0;
        }
        if (calls >= properties.maxCallsPerDay()) {
            throw new WeatherRateLimitException("Daily weather provider request limit reached");
        }
        calls++;
    }
}
