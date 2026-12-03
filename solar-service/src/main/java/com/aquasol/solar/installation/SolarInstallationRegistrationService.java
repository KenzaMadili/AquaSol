package com.aquasol.solar.installation;

import com.aquasol.solar.dto.CreateSolarInstallationRequest;
import com.aquasol.solar.dto.SolarInstallationResponseDTO;
import com.aquasol.solar.farm.FarmDirectory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class SolarInstallationRegistrationService {

    private final SolarInstallationRepository installations;
    private final FarmDirectory farmDirectory;

    public SolarInstallationRegistrationService(
            SolarInstallationRepository installations,
            FarmDirectory farmDirectory) {
        this.installations = installations;
        this.farmDirectory = farmDirectory;
    }

    @Transactional
    public SolarInstallationResponseDTO register(
            String authorization,
            CreateSolarInstallationRequest request) {

        String installationId = request.installationId().trim();
        Long farmId = request.farmId();

        if (installationId.isBlank() || installationId.length() > 120) {
            throw new IllegalArgumentException(
                    "installationId must contain between 1 and 120 characters");
        }

        List<Long> accessibleFarmIds = farmDirectory.farmIdsOf(authorization);

        if (accessibleFarmIds == null || !accessibleFarmIds.contains(farmId)) {
            throw new SolarFarmNotAccessibleException(farmId);
        }

        if (installations.existsById(installationId)) {
            throw new SolarInstallationConflictException(installationId);
        }

        SolarInstallation installation = new SolarInstallation(
                installationId,
                Instant.now(),
                farmId
        );

        try {
            SolarInstallation saved = installations.saveAndFlush(installation);

            return new SolarInstallationResponseDTO(
                    saved.getInstallationId(),
                    saved.getFarmId(),
                    saved.getFirstSeenAt()
            );
        } catch (DataIntegrityViolationException exception) {
            throw new SolarInstallationConflictException(installationId);
        }
    }
}