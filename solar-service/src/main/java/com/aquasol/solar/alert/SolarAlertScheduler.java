package com.aquasol.solar.alert;

import com.aquasol.solar.installation.SolarInstallationRepository;
import com.aquasol.solar.measurement.MeasurementType;
import com.aquasol.solar.measurement.SolarMeasurementRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;

@Component
public class SolarAlertScheduler {
    private final SolarInstallationRepository installations;
    private final SolarMeasurementRepository measurements;
    private final SolarAlertPublisher alerts;
    private final Duration staleAfter;
    private final Duration firstMeasurementGrace;
    private final double lowProductionWatts;
    private final int daylightStartHour;
    private final int daylightEndHour;
    private final ZoneId zone;

    public SolarAlertScheduler(SolarInstallationRepository installations, SolarMeasurementRepository measurements,
            SolarAlertPublisher alerts,
            @Value("${solar.stale-after:PT5M}") Duration staleAfter,
            @Value("${solar.alerts.first-measurement-grace:PT15M}") Duration firstMeasurementGrace,
            @Value("${solar.alerts.low-production-watts:500}") double lowProductionWatts,
            @Value("${solar.alerts.daylight-start-hour:7}") int daylightStartHour,
            @Value("${solar.alerts.daylight-end-hour:18}") int daylightEndHour,
            @Value("${solar.alerts.time-zone:Africa/Casablanca}") String zone) {
        this.installations = installations; this.measurements = measurements; this.alerts = alerts;
        this.staleAfter = staleAfter; this.firstMeasurementGrace = firstMeasurementGrace;
        this.lowProductionWatts = lowProductionWatts; this.daylightStartHour = daylightStartHour;
        this.daylightEndHour = daylightEndHour; this.zone = ZoneId.of(zone);
    }

    @Scheduled(fixedDelayString = "${solar.alerts.scan-interval-ms:300000}", initialDelay = 20000)
    public void checkInstallations() {
        Instant now = Instant.now();
        boolean daylight = now.atZone(zone).getHour() >= daylightStartHour && now.atZone(zone).getHour() < daylightEndHour;
        for (var installation : installations.findAllByOrderByFirstSeenAtAscInstallationIdAsc()) {
            String id = installation.getInstallationId();
            var latest = measurements.findFirstByInstallation_InstallationIdOrderByMeasuredAtDesc(id);
            if (latest.isEmpty()) {
                if (!installation.getFirstSeenAt().isAfter(now.minus(firstMeasurementGrace))) {
                    alerts.publish(installation.getFarmId(), id, "SOLAR_MISSING_DATA", "MEDIUM",
                            "No solar production measurements have been received for this installation.", now,
                            Map.of("firstSeenAt", installation.getFirstSeenAt().toString()));
                }
                continue;
            }
            var power = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                    id, MeasurementType.POWER);
            if (power.isEmpty()) {
                alerts.publish(installation.getFarmId(), id, "SOLAR_MISSING_DATA", "MEDIUM",
                        "No solar power measurement is available for this installation.", now,
                        Map.of("latestMeasurementAt", latest.get().getMeasuredAt().toString()));
                continue;
            }
            Instant lastAt = power.get().getMeasuredAt();
            if (lastAt.isBefore(now.minus(staleAfter))) {
                alerts.publish(installation.getFarmId(), id, "SOLAR_INSTALLATION_OFFLINE", "HIGH",
                        "Solar installation data is stale; the installation may be offline.", now,
                        Map.of("lastMeasurementAt", lastAt.toString()));
                continue;
            }
            if (!daylight) continue;
            double watts = power.get().getValue();
            if (watts <= 0) alerts.publish(installation.getFarmId(), id, "SOLAR_NO_PRODUCTION", "HIGH",
                    "No solar production measured during expected daylight hours.", power.get().getMeasuredAt(),
                    Map.of("powerWatts", Double.toString(watts), "timeZone", zone.getId()));
            else if (watts < lowProductionWatts) alerts.publish(installation.getFarmId(), id,
                    "SOLAR_LOW_PRODUCTION", "MEDIUM", "Solar production is below the configured threshold.",
                    power.get().getMeasuredAt(), Map.of("powerWatts", Double.toString(watts),
                            "thresholdWatts", Double.toString(lowProductionWatts), "timeZone", zone.getId()));
        }
    }
}
