
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.dto.PumpStatusResponseDTO;
import com.aquasol.irrigation.entity.Pump;
import com.aquasol.irrigation.enums.PumpStatus;
import com.aquasol.irrigation.repository.PumpRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class PumpStatusService {

    private final PumpRepository pumpRepository;
    private final Clock clock;
    private final long staleAfterSeconds;

    public PumpStatusService(
            PumpRepository pumpRepository,
            Clock clock,
            @Value("${simulation.pump.status-stale-after-seconds:300}")
            long staleAfterSeconds
    ) {
        this.pumpRepository = pumpRepository;
        this.clock = clock;
        this.staleAfterSeconds = staleAfterSeconds;
    }

    @Transactional
    public Pump getOrCreatePump(
            Long farmId,
            Long parcelId,
            Long userId
    ) {
        return pumpRepository.findByParcelId(parcelId)
                .map(pump -> {
                    if (!pump.getFarmId().equals(farmId)
                            || !pump.getUserId().equals(userId)) {
                        throw new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Pump not found."
                        );
                    }
                    return pump;
                })
                .orElseGet(() -> pumpRepository.save(
                        new Pump(farmId, parcelId, userId)
                ));
    }

    /** Rejects known unsafe states before starting a recommendation-driven irrigation. */
    @Transactional(readOnly = true)
    public void verifyStartAvailable(Long farmId, Long parcelId, Long userId) {
        pumpRepository.findByParcelId(parcelId).ifPresent(pump -> {
            if (!pump.getFarmId().equals(farmId) || !pump.getUserId().equals(userId)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pump not found.");
            }
            if (pump.getStatus() == PumpStatus.RUNNING) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Pump is already running.");
            }
            if (pump.getStatus() == PumpStatus.ERROR) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Pump is in an error state.");
            }
        });
    }

    @Transactional
    public void confirmRunning(
            Long farmId,
            Long parcelId,
            Long userId,
            Long irrigationId
    ) {
        Pump pump = getOrCreatePump(farmId, parcelId, userId);
        pump.confirmRunning(irrigationId, Instant.now(clock));
        pumpRepository.save(pump);
    }

    @Transactional
    public void confirmStopped(
            Long farmId,
            Long parcelId,
            Long userId
    ) {
        Pump pump = getOrCreatePump(farmId, parcelId, userId);
        pump.confirmStopped(Instant.now(clock));
        pumpRepository.save(pump);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordCommandFailure(
            Long farmId,
            Long parcelId,
            Long userId,
            String message
    ) {
        Pump pump = getOrCreatePump(farmId, parcelId, userId);
        pump.recordCommandFailure(message);
        pumpRepository.save(pump);
    }

    @Transactional(readOnly = true)
    public PumpStatusResponseDTO getPumpStatus(
            Long pumpId,
            Long userId
    ) {
        Pump pump = pumpRepository.findByIdAndUserId(pumpId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Pump not found."
                ));

        return toResponse(pump);
    }

    @Transactional(readOnly = true)
    public List<PumpStatusResponseDTO> getPumpsByFarm(
            Long farmId,
            Long userId
    ) {
        return pumpRepository
                .findByFarmIdAndUserIdOrderByIdAsc(farmId, userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private PumpStatusResponseDTO toResponse(Pump pump) {
        Instant now = Instant.now(clock);

        boolean stale = pump.getLastUpdatedAt() == null
                || pump.getLastUpdatedAt().isBefore(
                now.minusSeconds(staleAfterSeconds)
        );

        String message = pump.getLastCommandMessage();

        if (message == null || message.isBlank()) {
            if (pump.getLastUpdatedAt() == null) {
                message = "Pump status has not yet been confirmed.";
            } else if (stale) {
                message = "Pump status data is outdated.";
            } else {
                message = "Pump status is up to date.";
            }
        }

        return new PumpStatusResponseDTO(
                pump.getId(),
                pump.getStatus(),
                pump.getLastUpdatedAt(),
                pump.getParcelId(),
                pump.getActiveIrrigationId(),
                stale,
                message
        );
    }
}
