package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.aquasol.irrigation.repository.IrrigationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Stops recommendation-driven immediate irrigations once their validated duration elapses. */
@Component
public class IrrigationDurationScheduler {
    private static final Logger log = LoggerFactory.getLogger(IrrigationDurationScheduler.class);
    private final IrrigationRepository repository;
    private final IrrigationService irrigationService;
    private final Clock clock;

    public IrrigationDurationScheduler(IrrigationRepository repository, IrrigationService irrigationService, Clock clock) {
        this.repository = repository;
        this.irrigationService = irrigationService;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 5000)
    public void stopExpiredIrrigations() {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneId.systemDefault());
        for (Irrigation irrigation : repository.findByStatusAndPlannedDurationMinutesIsNotNull(IrrigationStatus.RUNNING)) {
            if (irrigation.getStartedAt().plusMinutes(irrigation.getPlannedDurationMinutes()).isAfter(now)) continue;
            try {
                irrigationService.stopIrrigation(irrigation.getId(), irrigation.getUserId());
            } catch (Exception exception) {
                log.warn("Automatic stop for irrigation {} failed; it will be retried.", irrigation.getId(), exception);
            }
        }
    }
}
