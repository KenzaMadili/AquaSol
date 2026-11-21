package com.aquasol.notification.alert;

import java.util.List;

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

    public AlertService(AlertRepository repository, FarmDirectory farmDirectory) {
        this.repository = repository;
        this.farmDirectory = farmDirectory;
    }

    public AlertPageResponse list(String authorization, AlertSeverity severity, AlertStatus status,
                                  int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("page doit etre >= 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size doit etre entre 1 et " + MAX_PAGE_SIZE);
        }

        // Le Farm Service dit quelles exploitations appartiennent a l utilisateur : on ne fait jamais
        // confiance a un farmId fourni par le client.
        List<Long> farmIds = farmDirectory.farmIdsOf(authorization);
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
}
