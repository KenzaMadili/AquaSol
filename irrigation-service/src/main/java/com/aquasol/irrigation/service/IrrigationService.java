
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.aquasol.irrigation.repository.IrrigationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IrrigationService {
    private static final Logger log = LoggerFactory.getLogger(IrrigationService.class);

    private final IrrigationRepository irrigationRepository;
    private final FarmServiceClient farmServiceClient;
    private final PumpSimulator pumpSimulator;
    private final PumpStatusService pumpStatusService;
    private IrrigationWaterEventPublisher waterEventPublisher;
    private WaterServiceClient waterServiceClient;
    private SoilEffect soilEffect;
    @Value("${alerts.irrigation.pump-flow-liters-per-minute:10}") private double pumpFlowLitersPerMinute = 10;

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

    @Autowired
    public void setWaterEventPublisher(IrrigationWaterEventPublisher publisher) { this.waterEventPublisher = publisher; }

    @Autowired
    public void setWaterServiceClient(WaterServiceClient client) { this.waterServiceClient = client; }

    @Autowired(required = false)
    public void setSoilEffect(SoilEffect soilEffect) { this.soilEffect = soilEffect; }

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

        checkPlannedWaterAvailability(farmId, parcelId, plannedDurationMinutes, authorizationHeader);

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

        Irrigation newIrrigation = new Irrigation(farmId, parcelId, userId, plannedDurationMinutes);
        // Vitesse de remontee de l'humidite d'apres la surface et la culture (meme calcul que la recommandation)
        if (soilEffect != null) {
            newIrrigation.setSoilGainPercentPerHour(soilEffect.forParcel(farmId, parcelId, authorizationHeader));
        }
        Irrigation irrigation = irrigationRepository.save(newIrrigation);

        boolean started = pumpSimulator.startPump(irrigation.getId());

        if (!started) {
            if (waterEventPublisher != null) {
                waterEventPublisher.publishStartFailure(farmId, parcelId, irrigation.getId(), "Pump start command failed.");
            }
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
            if (waterEventPublisher != null) waterEventPublisher.publishInterrupted(irrigation, "Pump stop command failed.");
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

        Irrigation saved = irrigationRepository.save(irrigation);
        if (waterEventPublisher != null) {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() { waterEventPublisher.publishCompleted(saved); }
                });
            } else {
                waterEventPublisher.publishCompleted(saved);
            }
        }
        return saved;
    }

    private void checkPlannedWaterAvailability(Long farmId, Long parcelId, Integer durationMinutes,
                                               String authorizationHeader) {
        if (durationMinutes == null || waterServiceClient == null || waterEventPublisher == null) return;
        try {
            waterServiceClient.getAvailability(farmId, authorizationHeader).ifPresent(availability -> {
                double requiredLiters = durationMinutes * pumpFlowLitersPerMinute;
                if (availability.availableLiters() < requiredLiters) {
                    waterEventPublisher.publishInsufficientWater(farmId, parcelId, durationMinutes,
                            availability.availableLiters(), requiredLiters);
                }
            });
        } catch (RuntimeException exception) {
            // Water availability is advisory for this alert. A lookup failure must not change existing start behavior.
            log.warn("Could not check water availability for farm {} before irrigation", farmId, exception);
        }
    }
}
