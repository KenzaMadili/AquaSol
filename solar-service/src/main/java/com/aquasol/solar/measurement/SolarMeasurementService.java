package com.aquasol.solar.measurement;

import com.aquasol.solar.dto.SolarAvailabilityResponseDTO;
import com.aquasol.solar.dto.SolarHistoryItemDTO;
import com.aquasol.solar.dto.SolarHistoryResponseDTO;
import com.aquasol.solar.dto.SolarFarmAvailabilityResponseDTO;
import com.aquasol.solar.dto.SolarInstallationResponseDTO;
import com.aquasol.solar.dto.SolarLatestMeasurementResponseDTO;
import com.aquasol.solar.dto.SolarProductionResponseDTO;
import com.aquasol.solar.installation.SolarInstallationNotFoundException;
import com.aquasol.solar.installation.SolarInstallationRepository;
import com.aquasol.solar.farm.FarmDirectory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class SolarMeasurementService {
    private static final Set<String> HISTORY_SORTS = Set.of("measuredAt", "value", "measurementType");
    private final SolarInstallationRepository installations;
    private final SolarMeasurementRepository measurements;
    private final FarmDirectory farmDirectory;

    @Value("${solar.stale-after:PT5M}")
    private Duration staleAfter;

    public SolarMeasurementService(SolarInstallationRepository installations, SolarMeasurementRepository measurements,
                                   FarmDirectory farmDirectory) {
        this.installations = installations;
        this.measurements = measurements;
        this.farmDirectory = farmDirectory;
    }


    public SolarProductionResponseDTO production(String authorization, String installationId) {
        requireOwnedInstallation(authorization, installationId);
        var power = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                installationId, MeasurementType.POWER);
        var energy = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                installationId, MeasurementType.ENERGY);
        // The installation has already been validated above. No readings yet is a valid empty state,
        // not a missing installation; the response DTO allows nullable values and measuredAt.
        Instant powerMeasuredAt = power.map(SolarMeasurement::getMeasuredAt).orElse(null);
        Instant energyMeasuredAt = energy.map(SolarMeasurement::getMeasuredAt).orElse(null);
        // One timestamp represents the combined pair conservatively: it must not make an older metric look fresh.
        Instant measuredAt = powerMeasuredAt == null ? energyMeasuredAt
                : energyMeasuredAt == null || powerMeasuredAt.isBefore(energyMeasuredAt)
                        ? powerMeasuredAt : energyMeasuredAt;
        Double powerValue = power.map(SolarMeasurement::getValue).orElse(null);
        Double energyValue = energy.map(SolarMeasurement::getValue).orElse(null);
        Instant now = Instant.now();
        String status = freshnessStatus(measuredAt, powerValue != null && energyValue != null, now);
        return new SolarProductionResponseDTO(installationId, powerValue, energyValue, "W", "Wh", measuredAt,
                status, statusReason(status));
    }

    public SolarLatestMeasurementResponseDTO latest(String authorization, String installationId) {
        requireOwnedInstallation(authorization, installationId);
        SolarMeasurement measurement = measurements.findFirstByInstallation_InstallationIdOrderByMeasuredAtDesc(installationId)
                .orElseThrow(() -> new SolarInstallationNotFoundException(installationId));
        return new SolarLatestMeasurementResponseDTO(measurement.getMeasurementId(), installationId,
                measurement.getValue(), measurement.getMeasurementType(), measurement.getUnit(),
                measurement.getMeasuredAt(), measurement.getEventId());
    }

    public SolarAvailabilityResponseDTO availability(String authorization, String installationId, Instant from, Instant to) {
        requireOwnedInstallation(authorization, installationId);
        Instant latest = measurements.findFirstByInstallation_InstallationIdOrderByMeasuredAtDesc(installationId)
                .map(SolarMeasurement::getMeasuredAt)
                .orElseThrow(() -> new SolarInstallationNotFoundException(installationId));
        var latestPower = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                installationId, MeasurementType.POWER);
        var latestEnergy = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                installationId, MeasurementType.ENERGY);
        Instant earliest = measurements.findFirstEnergyTime(installationId).orElse(latest);
        Instant start = from == null ? earliest : from;
        Instant end = to == null ? latest : to;
        validateRange(start, end);
        double produced = measurements.sumProducedEnergy(installationId, start, end);
        Double consumed = measurements.sumConsumedEnergy(installationId, start, end).orElse(null);
        Double stored = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeAndMeasuredAtLessThanEqualOrderByMeasuredAtDesc(
                installationId, MeasurementType.STORAGE, end).map(SolarMeasurement::getValue).orElse(null);
        String status = freshnessStatus(latest, latestPower.isPresent() && latestEnergy.isPresent(), Instant.now());
        String calculationStatus = consumed == null && stored == null
                ? "NET_UNAVAILABLE_NO_CONSUMPTION_OR_STORAGE_DATA"
                : consumed == null ? "NET_UNAVAILABLE_NO_CONSUMPTION_DATA"
                : stored == null ? "NET_UNAVAILABLE_NO_STORAGE_DATA"
                : "NET_AVAILABLE_FROM_STORED_ENERGY";
        Double available = consumed == null || stored == null ? null : stored;
        return new SolarAvailabilityResponseDTO(installationId, produced, consumed, stored, available,
                "Wh", start, end, calculationStatus,
                latest, status, statusReason(status));
    }

    public SolarFarmAvailabilityResponseDTO farmAvailability(
            String authorization, Long farmId, Instant from, Instant to) {
        List<Long> farmIds = farmDirectory.farmIdsOf(authorization);
        if (farmId == null || !farmIds.contains(farmId)) {
            throw new com.aquasol.solar.installation.SolarFarmNotAccessibleException(farmId);
        }

        Instant now = Instant.now();
        Instant end = to == null ? now : to;
        Instant start = from == null ? end.minus(Duration.ofHours(24)) : from;
        validateRange(start, end);

        List<com.aquasol.solar.installation.SolarInstallation> farmInstallations =
                installations.findByFarmIdInOrderByFirstSeenAtAscInstallationIdAsc(List.of(farmId));
        if (farmInstallations.isEmpty()) {
            return new SolarFarmAvailabilityResponseDTO(farmId, 0, 0, "NO_DATA", "NO_INSTALLATION_FOR_FARM",
                    null, "W", null, "Wh", null,
                    "NET_ENERGY_REQUIRES_CONSUMPTION_AND_STORAGE_DATA", null, start, end);
        }

        int measuredCount = 0;
        int freshCount = 0;
        double currentPower = 0.0;
        double producedEnergy = 0.0;
        double consumedEnergy = 0.0;
        double storedEnergy = 0.0;
        boolean hasEnergy = false;
        boolean hasStorage = false;
        Instant oldestLatestMeasurement = null;
        for (var installation : farmInstallations) {
            String id = installation.getInstallationId();
            var latest = measurements.findFirstByInstallation_InstallationIdOrderByMeasuredAtDesc(id);
            var power = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                    id, MeasurementType.POWER);
            var energy = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeOrderByMeasuredAtDesc(
                    id, MeasurementType.ENERGY);
            if (latest.isEmpty()) continue;
            measuredCount++;
            Instant latestAt = latest.get().getMeasuredAt();
            oldestLatestMeasurement = oldestLatestMeasurement == null || latestAt.isBefore(oldestLatestMeasurement)
                    ? latestAt : oldestLatestMeasurement;
            boolean complete = power.isPresent() && energy.isPresent();
            Instant pairAt = power.isEmpty() ? energy.map(SolarMeasurement::getMeasuredAt).orElse(latestAt)
                    : energy.isEmpty() ? power.get().getMeasuredAt()
                    : power.get().getMeasuredAt().isBefore(energy.get().getMeasuredAt())
                            ? power.get().getMeasuredAt() : energy.get().getMeasuredAt();
            String itemStatus = freshnessStatus(pairAt, complete, now);
            if ("AVAILABLE".equals(itemStatus)) {
                freshCount++;
                currentPower += power.orElseThrow().getValue();
            }
            if (energy.isPresent()) {
                hasEnergy = true;
                producedEnergy += measurements.sumProducedEnergy(id, start, end);
            }
            consumedEnergy += measurements.sumConsumedEnergy(id, start, end).orElse(0.0);
            var stored = measurements.findFirstByInstallation_InstallationIdAndMeasurementTypeAndMeasuredAtLessThanEqualOrderByMeasuredAtDesc(
                    id, MeasurementType.STORAGE, end);
            if (stored.isPresent()) { hasStorage = true; storedEnergy += stored.get().getValue(); }
        }

        String status;
        String reason;
        if (measuredCount == 0) {
            status = "NO_DATA";
            reason = "NO_MEASUREMENTS";
        } else if (freshCount == farmInstallations.size()) {
            status = "AVAILABLE";
            reason = null;
        } else if (freshCount > 0) {
            status = "PARTIAL";
            reason = "SOME_INSTALLATIONS_HAVE_MISSING_OR_STALE_MEASUREMENTS";
        } else {
            status = "STALE";
            reason = "NO_FRESH_SOLAR_MEASUREMENTS";
        }
        return new SolarFarmAvailabilityResponseDTO(farmId, farmInstallations.size(), freshCount,
                status, reason, freshCount == 0 ? null : currentPower, "W",
                hasEnergy ? producedEnergy : null, "Wh", hasStorage ? storedEnergy : null,
                hasStorage ? "NET_AVAILABLE_FROM_STORED_ENERGY" : "NET_UNAVAILABLE_NO_STORAGE_DATA",
                oldestLatestMeasurement, start, end);
    }

    private String freshnessStatus(Instant measuredAt, boolean complete, Instant now) {
        if (measuredAt == null) return "NO_DATA";
        if (measuredAt.isAfter(now)) return "INVALID_FUTURE_TIMESTAMP";
        if (staleAfter == null || staleAfter.isNegative() || measuredAt.plus(staleAfter).isBefore(now)) {
            return "STALE";
        }
        if (!complete) return "PARTIAL";
        return "AVAILABLE";
    }

    private String statusReason(String status) {
        return switch (status) {
            case "NO_DATA" -> "NO_MEASUREMENTS";
            case "PARTIAL" -> "POWER_OR_ENERGY_MEASUREMENT_MISSING";
            case "STALE" -> "MEASUREMENT_OLDER_THAN_" + staleAfter;
            case "INVALID_FUTURE_TIMESTAMP" -> "MEASUREMENT_TIMESTAMP_IS_IN_THE_FUTURE";
            default -> null;
        };
    }

    public List<SolarInstallationResponseDTO> installations(String authorization) {
        List<Long> farmIds = farmDirectory.farmIdsOf(authorization);
        if (farmIds.isEmpty()) return List.of();
        return installations.findByFarmIdInOrderByFirstSeenAtAscInstallationIdAsc(farmIds).stream()
                .map(item -> new SolarInstallationResponseDTO(
                        item.getInstallationId(), item.getFarmId(), item.getFirstSeenAt()))
                .toList();
    }

    public SolarHistoryResponseDTO history(String authorization, String installationId, Instant from, Instant to,
                                           int page, int size, String sort, MeasurementType type) {
        requireOwnedInstallation(authorization, installationId);
        if (page < 0 || size < 1 || size > 200) {
            throw new IllegalArgumentException("page must be >= 0 and size must be between 1 and 200");
        }
        Instant start = from == null ? Instant.EPOCH : from;
        Instant end = to == null ? Instant.parse("9999-12-31T23:59:59Z") : to;
        validateRange(start, end);
        Sort sorting = parseSort(sort);
        var pageable = PageRequest.of(page, size, sorting);
        var result = type == null
                ? measurements.findByInstallation_InstallationIdAndMeasuredAtBetween(installationId, start, end, pageable)
                : measurements.findByInstallation_InstallationIdAndMeasurementTypeAndMeasuredAtBetween(
                        installationId, type, start, end, pageable);
        var items = result.getContent().stream().map(item -> new SolarHistoryItemDTO(
                item.getMeasurementId(), installationId, item.getValue(), item.getMeasurementType(),
                item.getUnit(), item.getMeasuredAt())).toList();
        return new SolarHistoryResponseDTO(installationId, items, result.getTotalElements(),
                result.getNumber(), result.getSize(), result.getTotalPages());
    }

    private void requireOwnedInstallation(String authorization, String installationId) {
        if (installationId == null || installationId.isBlank() || installationId.length() > 120) {
            throw new SolarInstallationNotFoundException(installationId == null ? "" : installationId);
        }
        var installation = installations.findById(installationId)
                .orElseThrow(() -> new SolarInstallationNotFoundException(installationId));
        if (!farmDirectory.farmIdsOf(authorization).contains(installation.getFarmId())) {
            throw new SolarInstallationNotFoundException(installationId);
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
