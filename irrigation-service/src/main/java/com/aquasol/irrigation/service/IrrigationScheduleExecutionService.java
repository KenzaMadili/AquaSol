
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.Irrigation;
import com.aquasol.irrigation.entity.IrrigationSchedule;
import com.aquasol.irrigation.enums.IrrigationScheduleStatus;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.aquasol.irrigation.repository.IrrigationRepository;
import com.aquasol.irrigation.repository.IrrigationScheduleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class IrrigationScheduleExecutionService {

    private static final Logger log =
            LoggerFactory.getLogger(IrrigationScheduleExecutionService.class);

    private final IrrigationScheduleRepository scheduleRepository;
    private final IrrigationRepository irrigationRepository;
    private final PumpSimulator pumpSimulator;
    private final Clock clock;

    public IrrigationScheduleExecutionService(
            IrrigationScheduleRepository scheduleRepository,
            IrrigationRepository irrigationRepository,
            PumpSimulator pumpSimulator,
            Clock clock) {

        this.scheduleRepository = scheduleRepository;
        this.irrigationRepository = irrigationRepository;
        this.pumpSimulator = pumpSimulator;
        this.clock = clock;
    }

    @Transactional
    public void executeSchedule(Long scheduleId) {

        IrrigationSchedule schedule = scheduleRepository
                .findByIdForUpdate(scheduleId)
                .orElse(null);

        if (schedule == null
                || schedule.getStatus() != IrrigationScheduleStatus.SCHEDULED) {
            return;
        }

        Instant now = Instant.now(clock);

        if (schedule.getScheduledAt().isAfter(now)) {
            return;
        }

        boolean alreadyRunning =
                irrigationRepository.existsByParcelIdAndStatus(
                        schedule.getParcelId(),
                        IrrigationStatus.RUNNING
                );

        if (alreadyRunning) {
            schedule.markAsFailed();
            log.warn(
                    "Schedule {} failed: another irrigation is running.",
                    scheduleId
            );
            return;
        }

        if (!pumpSimulator.startPump(scheduleId)) {
            schedule.markAsFailed();
            log.error("Pump start failed for schedule {}.", scheduleId);
            return;
        }

        Irrigation irrigation = new Irrigation(
                schedule.getFarmId(),
                schedule.getParcelId(),
                schedule.getUserId()
        );

        irrigation = irrigationRepository.save(irrigation);

        schedule.markAsRunning(irrigation.getId(), now);

        scheduleRepository.save(schedule);

        log.info(
                "Schedule {} started. Irrigation ID: {}",
                scheduleId,
                irrigation.getId()
        );
    }

    @Transactional
    public void completeSchedule(Long scheduleId) {

        IrrigationSchedule schedule = scheduleRepository
                .findByIdForUpdate(scheduleId)
                .orElse(null);

        if (schedule == null
                || schedule.getStatus() != IrrigationScheduleStatus.RUNNING) {
            return;
        }

        Instant now = Instant.now(clock);

        Instant expectedEnd = schedule.getStartedAt()
                .plusSeconds(schedule.getDurationMinutes() * 60L);

        if (expectedEnd.isAfter(now)) {
            return;
        }

        Long irrigationId = schedule.getIrrigationId();

        if (irrigationId == null) {
            schedule.markAsFailed();
            log.error("Schedule {} has no associated irrigation.", scheduleId);
            return;
        }

        boolean stopped = pumpSimulator.stopPump(irrigationId);

        if (!stopped) {
            log.error(
                    "Pump stop failed for schedule {}. It will be retried.",
                    scheduleId
            );
            return;
        }

        Irrigation irrigation = irrigationRepository.findById(irrigationId)
                .orElse(null);

        if (irrigation == null) {
            schedule.markAsFailed();
            log.error(
                    "Irrigation {} not found for schedule {}.",
                    irrigationId,
                    scheduleId
            );
            return;
        }

        irrigation.complete();
        irrigationRepository.save(irrigation);

        schedule.markAsCompleted(now);
        scheduleRepository.save(schedule);

        log.info(
                "Schedule {} completed successfully.",
                scheduleId
        );
    }
}