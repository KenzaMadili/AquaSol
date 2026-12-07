package com.aquasol.solar.ingest;

import com.aquasol.solar.dto.SolarMeasurementEventDTO;
import com.aquasol.solar.installation.SolarInstallation;
import com.aquasol.solar.installation.SolarInstallationRepository;
import com.aquasol.solar.measurement.MeasurementType;
import com.aquasol.solar.measurement.SolarMeasurement;
import com.aquasol.solar.measurement.SolarMeasurementRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

@Service
public class SolarIngestService {
    private final SolarInstallationRepository installations;
    private final SolarMeasurementRepository measurements;
    private Clock clock = Clock.systemUTC();

    /** A reading dated further in the future than this is refused (clock skew tolerance). */
    @Value("${solar.max-clock-skew:PT2M}")
    private Duration maxClockSkew = Duration.ofMinutes(2);

    public SolarIngestService(SolarInstallationRepository installations, SolarMeasurementRepository measurements) {
        this.installations = installations;
        this.measurements = measurements;
    }

    @Transactional
    public List<SolarMeasurementEventDTO> ingest(SolarSimulatorEvent event) {
        validate(event);
        SolarInstallation installation = installations.findById(event.systemId()).orElseGet(() ->
                installations.save(new SolarInstallation(event.systemId(), event.timestamp(), event.farmId())));
        if (!installation.getFarmId().equals(event.farmId())) {
            throw new InvalidSolarEventException("Solar installation farmId cannot change after registration");
        }
        String eventId = event.systemId() + ":" + event.timestamp();
        var power = new SolarMeasurementEventDTO(event.systemId(), event.powerWatts(), MeasurementType.POWER,
                "W", event.timestamp(), eventId);
        var energy = new SolarMeasurementEventDTO(event.systemId(), event.availableEnergyWh(), MeasurementType.ENERGY,
                "Wh", event.timestamp(), eventId);
        saveIfNew(installation, power);
        saveIfNew(installation, energy);
        var result = new java.util.ArrayList<>(List.of(power, energy));
        if (event.consumedEnergyWh() != null) {
            var consumed = new SolarMeasurementEventDTO(event.systemId(), event.consumedEnergyWh(),
                    MeasurementType.CONSUMPTION, "Wh", event.timestamp(), eventId);
            saveIfNew(installation, consumed);
            result.add(consumed);
        }
        if (event.storedEnergyWh() != null) {
            var stored = new SolarMeasurementEventDTO(event.systemId(), event.storedEnergyWh(),
                    MeasurementType.STORAGE, "Wh", event.timestamp(), eventId);
            saveIfNew(installation, stored);
            result.add(stored);
        }
        return List.copyOf(result);
    }

    private void saveIfNew(SolarInstallation installation, SolarMeasurementEventDTO dto) {
        String id = stableId(dto.installationId(), dto.measuredAt(), dto.measurementType());
        if (!measurements.existsById(id)) {
            measurements.save(new SolarMeasurement(id, installation, dto.value(), dto.measurementType(),
                    dto.unit(), dto.measuredAt(), dto.eventId()));
        }
    }

    /** Test seam: fixed clock. */
    public void setClock(Clock clock) { this.clock = clock; }

    private void validate(SolarSimulatorEvent event) {
        if (event == null || event.systemId() == null || event.systemId().isBlank()
                || event.systemId().length() > 120 || event.timestamp() == null) {
            throw new InvalidSolarEventException("Solar event requires a valid systemId and timestamp");
        }
        if (event.farmId() == null || event.farmId() <= 0) {
            throw new InvalidSolarEventException("Solar event requires a positive farmId");
        }
        // A future reading would stay "latest" for days and hide the real ones (e.g. an old accelerated simulator).
        if (event.timestamp().isAfter(clock.instant().plus(maxClockSkew))) {
            throw new InvalidSolarEventException("Solar event timestamp is in the future");
        }
        if (event.powerWatts() == null || event.availableEnergyWh() == null
                || !Double.isFinite(event.powerWatts()) || !Double.isFinite(event.availableEnergyWh())
                || event.powerWatts() < 0 || event.availableEnergyWh() < 0) {
            throw new InvalidSolarEventException("Solar power and energy must be finite and non-negative");
        }
        if ((event.consumedEnergyWh() != null && (!Double.isFinite(event.consumedEnergyWh()) || event.consumedEnergyWh() < 0))
                || (event.storedEnergyWh() != null && (!Double.isFinite(event.storedEnergyWh()) || event.storedEnergyWh() < 0))) {
            throw new InvalidSolarEventException("Solar consumption and storage must be finite and non-negative");
        }
    }

    private String stableId(String installationId, Instant measuredAt, MeasurementType type) {
        String source = installationId + "|" + measuredAt + "|" + type;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(source.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", impossible);
        }
    }
}
