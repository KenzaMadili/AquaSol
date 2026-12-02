package com.aquasol.notification.alert;

import java.util.List;

import com.aquasol.notification.common.AlertAccessDeniedException;
import com.aquasol.notification.common.AlertNotFoundException;
import com.aquasol.notification.common.InvalidRequestException;
import com.aquasol.notification.farm.FarmDirectory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/** Consultation des alertes des exploitations de l utilisateur connecte. */
@Service
public class AlertService {

    static final int MAX_PAGE_SIZE = 100;

    private final AlertRepository repository;
    private final FarmDirectory farmDirectory;
    private final AlertContextMapper contextMapper;

    public AlertService(AlertRepository repository, FarmDirectory farmDirectory, AlertContextMapper contextMapper) {
        this.repository = repository;
        this.farmDirectory = farmDirectory;
        this.contextMapper = contextMapper;
    }

    public AlertPageResponse list(String authorization, AlertSeverity severity, AlertStatus status,
                                  int page, int size) {
        return list(authorization, severity, status, null, page, size);
    }

    public AlertPageResponse list(String authorization, AlertSeverity severity, AlertStatus status,
                                  Long requestedFarmId, int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("page doit etre >= 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size doit etre entre 1 et " + MAX_PAGE_SIZE);
        }

        // Le Farm Service dit quelles exploitations appartiennent a l utilisateur : on ne fait jamais
        // confiance a un farmId fourni par le client.
        List<Long> farmIds = farmDirectory.farmIdsOf(authorization);
        if (requestedFarmId != null) {
            if (!farmIds.contains(requestedFarmId)) {
                throw new AlertAccessDeniedException();
            }
            farmIds = List.of(requestedFarmId);
        }
        if (farmIds.isEmpty()) {
            return new AlertPageResponse(List.of(), page, size, 0, 0);
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<Alert> result;
        if (severity != null && status != null) {
            result = repository.findByFarmIdInAndSeverityAndStatus(farmIds, severity, status, pageable);
        } else if (severity != null) {
            result = repository.findByFarmIdInAndSeverity(farmIds, severity, pageable);
        } else if (status != null) {
            result = repository.findByFarmIdInAndStatus(farmIds, status, pageable);
        } else {
            result = repository.findByFarmIdIn(farmIds, pageable);
        }
        return new AlertPageResponse(
                result.getContent().stream().map(AlertResponseDTO::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    /**
     * AQUA-41 : detail d une alerte.
     *
     * @throws AlertNotFoundException     l alerte n existe pas (404)
     * @throws AlertAccessDeniedException l alerte n appartient pas a une exploitation de l utilisateur (403)
     */
    public AlertDetailsResponseDTO details(String authorization, long alertId) {
        Alert alert = repository.findById(alertId).orElseThrow(() -> new AlertNotFoundException(alertId));

        // Meme principe que list() : c est le Farm Service qui dit quelles exploitations sont a l utilisateur.
        List<Long> farmIds = farmDirectory.farmIdsOf(authorization);
        if (!farmIds.contains(alert.getFarmId())) {
            throw new AlertAccessDeniedException();
        }
        return AlertDetailsResponseDTO.from(alert, contextMapper.toSummary(alert.getMetadata()));
    }

    /** Modifie uniquement les statuts deja definis par le modele (NEW et READ). */
    public AlertResponseDTO updateStatus(String authorization, long alertId, AlertStatus status) {
        if (status == null) throw new InvalidRequestException("status obligatoire");
        List<Long> farmIds = farmDirectory.farmIdsOf(authorization);
        Alert alert = repository.findByIdAndFarmIdIn(alertId, farmIds)
                .orElseThrow(() -> new AlertAccessDeniedException());
        alert.setStatus(status);
        return AlertResponseDTO.from(repository.save(alert));
    }
}
