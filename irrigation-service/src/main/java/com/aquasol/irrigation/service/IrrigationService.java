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

    public IrrigationService(
            IrrigationRepository irrigationRepository,
            FarmServiceClient farmServiceClient) {

        this.irrigationRepository = irrigationRepository;
        this.farmServiceClient = farmServiceClient;
    }

    @Transactional
    public Irrigation startIrrigation(
            Long farmId,
            Long parcelId,
            Long userId,
            String authorizationHeader) {

        // 1. Vérifier que la parcelle appartient à l'utilisateur
        farmServiceClient.verifyParcelOwnership(
                farmId,
                parcelId,
                authorizationHeader
        );

        // 2. Vérifier qu'aucune irrigation n'est déjà en cours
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

        // 3. Créer et enregistrer l'irrigation
        Irrigation irrigation = new Irrigation(
                farmId,
                parcelId,
                userId
        );

        return irrigationRepository.save(irrigation);
    }
}