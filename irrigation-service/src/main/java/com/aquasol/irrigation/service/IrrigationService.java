
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.aquasol.irrigation.repository.IrrigationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IrrigationService {

    private final IrrigationRepository irrigationRepository;
    private final FarmServiceClient farmServiceClient;
    private final PumpSimulator pumpSimulator;
    private final PumpStatusService pumpStatusService;

    public IrrigationService(
            IrrigationRepository irrigationRepository,
            FarmServiceClient farmServiceClient,
            PumpSimulator pumpSimulator,
            PumpStatusService pumpStatusService
    ) {
        this.irrigationRepository = irrigationRepository;
        this.farmServiceClient = farmServiceClient;
        this.pumpSimulator = pumpSimulator;
        this.pumpStatusService = pumpStatusService;
    }

    @Transactional
    public Irrigation startIrrigation(
            Long farmId,
            Long parcelId,
            Long userId,
            String authorizationHeader
    ) {
        return startIrrigation(farmId, parcelId, userId, authorizationHeader, null);
    }

    @Transactional
    public Irrigation startIrrigation(
            Long farmId,
            Long parcelId,
            Long userId,
            String authorizationHeader,
            Integer plannedDurationMinutes
    ) {
        if (plannedDurationMinutes != null && plannedDurationMinutes <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duration must be greater than zero.");
        }
        farmServiceClient.verifyParcelOwnership(
                farmId,
                parcelId,
                authorizationHeader
        );

        boolean alreadyRunning =
                irrigationRepository.existsByParcelIdAndStatus(
                        parcelId,
                        IrrigationStatus.RUNNING
                );

        if (alreadyRunning) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An irrigation is already running for this parcel."
            );
        }

        pumpStatusService.verifyStartAvailable(farmId, parcelId, userId);

        Irrigation irrigation = irrigationRepository.save(
                new Irrigation(farmId, parcelId, userId, plannedDurationMinutes)
        );

        boolean started = pumpSimulator.startPump(irrigation.getId());

        if (!started) {
            pumpStatusService.recordCommandFailure(
                    farmId,
                    parcelId,
                    userId,
                    "Pump start command failed."
            );

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Pump start command failed."
            );
        }

        pumpStatusService.confirmRunning(
                farmId,
                parcelId,
                userId,
                irrigation.getId()
        );

        return irrigation;
    }

    @Transactional
    public Irrigation stopIrrigation(Long irrigationId, Long userId) {

        Irrigation irrigation = irrigationRepository
                .findByIdAndUserId(irrigationId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Irrigation not found."
                ));

        if (irrigation.getStatus() != IrrigationStatus.RUNNING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only running irrigations can be stopped."
            );
        }

        boolean stopped = pumpSimulator.stopPump(irrigationId);

        if (!stopped) {
            pumpStatusService.recordCommandFailure(
                    irrigation.getFarmId(),
                    irrigation.getParcelId(),
                    irrigation.getUserId(),
                    "Pump stop command failed."
            );

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Pump stop command failed."
            );
        }

        pumpStatusService.confirmStopped(
                irrigation.getFarmId(),
                irrigation.getParcelId(),
                irrigation.getUserId()
        );

        irrigation.stop();

        return irrigationRepository.save(irrigation);
    }
}
