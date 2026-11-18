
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

    public IrrigationService(
            IrrigationRepository irrigationRepository,
            FarmServiceClient farmServiceClient,
            PumpSimulator pumpSimulator) {

        this.irrigationRepository = irrigationRepository;
        this.farmServiceClient = farmServiceClient;
        this.pumpSimulator = pumpSimulator;
    }

    @Transactional
    public Irrigation startIrrigation(
            Long farmId,
            Long parcelId,
            Long userId,
            String authorizationHeader) {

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

        Irrigation irrigation = new Irrigation(
                farmId,
                parcelId,
                userId
        );

        return irrigationRepository.save(irrigation);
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
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Pump stop command failed."
            );
        }

        irrigation.stop();

        return irrigationRepository.save(irrigation);
    }
}