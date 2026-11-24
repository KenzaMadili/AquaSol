package com.aquasol.simulation.solar;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

/** Generates a daylight-shaped solar output curve with small production variation. */
@Component
public class SolarSimulator {

    private static final double DAYLIGHT_START_HOUR = 6.0;
    private static final double DAYLIGHT_END_HOUR = 18.0;

    private final SolarProperties properties;
    private final Random random;
    private final AtomicReference<SolarReading> latest = new AtomicReference<>();
    private Instant simulatedTime;

    public SolarSimulator(SolarProperties properties, Clock clock, Random random) {
        this.properties = properties;
        this.random = random;
        this.simulatedTime = clock.instant();
        this.latest.set(readingAt(simulatedTime));
    }

    /** Advances simulated time by one configured interval and returns the new reading. */
    public synchronized SolarReading tick() {
        simulatedTime = simulatedTime.plus(Duration.ofMinutes(properties.stepMinutes()));
        SolarReading reading = readingAt(simulatedTime);
        latest.set(reading);
        return reading;
    }

    public SolarReading current() {
        return latest.get();
    }

    private SolarReading readingAt(Instant time) {
        double hour = time.atZone(ZoneOffset.UTC).getHour()
                + time.atZone(ZoneOffset.UTC).getMinute() / 60.0;
        double normalizedDaylight = (hour - DAYLIGHT_START_HOUR)
                / (DAYLIGHT_END_HOUR - DAYLIGHT_START_HOUR);

        double power = 0.0;
        if (normalizedDaylight > 0.0 && normalizedDaylight < 1.0) {
            // Half-sine curve: zero at sunrise/sunset and maximum at solar noon.
            double irradiance = Math.sin(Math.PI * normalizedDaylight);
            double variation = 0.90 + random.nextDouble() * 0.10;
            power = properties.peakPowerWatts() * irradiance * variation;
        }

        power = round1(Math.min(properties.peakPowerWatts(), Math.max(0.0, power)));
        double energy = round1(power * properties.stepMinutes() / 60.0);
        return new SolarReading(properties.systemId(), properties.farmId(), power, energy, time);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
