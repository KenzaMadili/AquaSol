package com.aquasol.notification.alert;

import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    boolean existsByEventId(String eventId);

    java.util.Optional<Alert> findByIdAndFarmIdIn(Long id, Collection<Long> farmIds);

    Page<Alert> findByFarmIdIn(Collection<Long> farmIds, Pageable pageable);

    Page<Alert> findByFarmIdInAndSeverity(Collection<Long> farmIds, AlertSeverity severity, Pageable pageable);

    Page<Alert> findByFarmIdInAndStatus(Collection<Long> farmIds, AlertStatus status, Pageable pageable);

    Page<Alert> findByFarmIdInAndSeverityAndStatus(Collection<Long> farmIds, AlertSeverity severity,
                                                   AlertStatus status, Pageable pageable);
}
