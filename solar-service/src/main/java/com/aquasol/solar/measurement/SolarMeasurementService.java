package com.aquasol.solar.measurement;

import com.aquasol.solar.dto.SolarAvailabilityResponseDTO;
import com.aquasol.solar.dto.SolarHistoryItemDTO;
import com.aquasol.solar.dto.SolarHistoryResponseDTO;
import com.aquasol.solar.dto.SolarLatestMeasurementResponseDTO;
import com.aquasol.solar.dto.SolarProductionResponseDTO;
import com.aquasol.solar.installation.SolarInstallationNotFoundException;
import com.aquasol.solar.installation.SolarInstallationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class SolarMeasurementService {
    private static final Set<String> HISTORY_SORTS = Set.of("measuredAt", "value", "measurementType");
    private final SolarInstallationRepository installations;
    private final SolarMeasurementRepository measurements;

    public SolarMeasurementService(SolarInstallationRepository installations, SolarMeasurementRepository measurements) {
        this.installations = installations;
        this.measurements = measurements;
    }

    public SolarProductionResponseDTO production(String installationId) {
        requireInstallation(installationId);
        var power = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                installationId, MeasurementType.POWER);
        var energy = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                installationId, MeasurementType.ENERGY);
        if (power.isEmpty() && energy.isEmpty()) throw new SolarInstallationNotFoundException(installationId);
        Instant measuredAt = power.map(SolarMeasurement::getMeasuredAt)
                .orElseGet(() -> energy.orElseThrow().getMeasuredAt());
        return new SolarProductionResponseDTO(installationId,
                power.map(SolarMeasurement::getValue).orElse(null),
                energy.map(SolarMeasurement::getValue).orElse(null), "W", "Wh", measuredAt);
    }

    public SolarLatestMeasurementResponseDTO latest(String installationId) {
        requireInstallation(installationId);
        SolarMeasurement measurement = measurements.findFirstByInstallation_InstallationIdOrderByMeasuredAtDesc(installationId)
                .orElseThrow(() -> new SolarInstallationNotFoundException(installationId));
        return new SolarLatestMeasurementResponseDTO(measurement.getMeasurementId(), installationId,
                measurement.getValue(), measurement.getMeasurementType(), measurement.getUnit(),
                measurement.getMeasuredAt(), measurement.getEventId());
    }

    public SolarAvailabilityResponseDTO availability(String installationId, Instant from, Instant to) {
        requireInstallation(installationId);
        Instant latest = measurements.findFirstByInstallation_InstallationIdOrderByMeasuredAtDesc(installationId)
                .map(SolarMeasurement::getMeasuredAt)
                .orElseThrow(() -> new SolarInstallationNotFoundException(installationId));
        Instant earliest = measurements.findFirstEnergyTime(installationId).orElse(latest);
        Instant start = from == null ? earliest : from;
        Instant end = to == null ? latest : to;
        validateRange(start, end);
        double produced = measurements.sumProducedEnergy(installationId, start, end);
        return new SolarAvailabilityResponseDTO(installationId, produced, null, null, null,
                "Wh", start, end, "NET_UNAVAILABLE_NO_CONSUMPTION_OR_STORAGE_DATA");
    }

    public SolarHistoryResponseDTO history(String installationId, Instant from, Instant to,
                                           int page, int size, String sort) {
        requireInstallation(installationId);
        if (page < 0 || size < 1 || size > 200) {
            throw new IllegalArgumentException("page must be >= 0 and size must be between 1 and 200");
        }
        Instant start = from == null ? Instant.EPOCH : from;
        Instant end = to == null ? Instant.parse("9999-12-31T23:59:59Z") : to;
        validateRange(start, end);
        Sort sorting = parseSort(sort);
        var result = measurements.findByInstallation_InstallationIdAndMeasuredAtBetween(
                installationId, start, end, PageRequest.of(page, size, sorting));
        var items = result.getContent().stream().map(item -> new SolarHistoryItemDTO(
                item.getMeasurementId(), installationId, item.getValue(), item.getMeasurementType(),
                item.getUnit(), item.getMeasuredAt())).toList();
        return new SolarHistoryResponseDTO(installationId, items, result.getTotalElements(),
                result.getNumber(), result.getSize(), result.getTotalPages());
    }

    private void requireInstallation(String installationId) {
        if (installationId == null || installationId.isBlank() || installationId.length() > 120
                || !installations.existsById(installationId)) {
            throw new SolarInstallationNotFoundException(installationId == null ? "" : installationId);
        }
    }

    private void validateRange(Instant from, Instant to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new IllegalArgumentException("to must be the same as or later than from");
        }
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) return Sort.by(Sort.Order.asc("measuredAt"));
        String[] parts = sort.split(",", -1);
        if (parts.length > 2 || !HISTORY_SORTS.contains(parts[0])) {
            throw new IllegalArgumentException("sort must be measuredAt, value, or measurementType with optional asc/desc");
        }
        Sort.Direction direction = parts.length == 1 ? Sort.Direction.ASC : Sort.Direction.fromString(parts[1]);
        return Sort.by(new Sort.Order(direction, parts[0]));
    }
}
