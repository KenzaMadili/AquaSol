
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
    private final PumpStatusService pumpStatusService;
    private final Clock clock;

    public IrrigationScheduleExecutionService(
            IrrigationScheduleRepository scheduleRepository,
            IrrigationRepository irrigationRepository,
            PumpSimulator pumpSimulator,
            PumpStatusService pumpStatusService,
            Clock clock
    ) {
        this.scheduleRepository = scheduleRepository;
        this.irrigationRepository = irrigationRepository;
        this.pumpSimulator = pumpSimulator;
        this.pumpStatusService = pumpStatusService;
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
            scheduleRepository.save(schedule);

            log.warn(
                    "Schedule {} failed: another irrigation is running.",
                    scheduleId
            );
            return;
        }

        Irrigation irrigation = irrigationRepository.save(
                new Irrigation(
                        schedule.getFarmId(),
                        schedule.getParcelId(),
                        schedule.getUserId()
                )
        );

        Long irrigationId = irrigation.getId();

        if (!pumpSimulator.startPump(irrigationId)) {

            irrigationRepository.delete(irrigation);

            pumpStatusService.recordCommandFailure(
                    schedule.getFarmId(),
                    schedule.getParcelId(),
                    schedule.getUserId(),
                    "Scheduled pump start command failed."
            );

            schedule.markAsFailed();
            scheduleRepository.save(schedule);

            log.error(
                    "Pump start failed for schedule {}.",
                    scheduleId
            );
            return;
        }

        pumpStatusService.confirmRunning(
                schedule.getFarmId(),
                schedule.getParcelId(),
                schedule.getUserId(),
                irrigationId
        );

        schedule.markAsRunning(irrigationId, now);
        scheduleRepository.save(schedule);

        log.info(
                "Schedule {} started. Irrigation ID: {}",
                scheduleId,
                irrigationId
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
            scheduleRepository.save(schedule);

            log.error(
                    "Schedule {} has no associated irrigation.",
                    scheduleId
            );
            return;
        }

        Irrigation irrigation = irrigationRepository.findById(irrigationId)
                .orElse(null);

        if (irrigation == null) {
            schedule.markAsFailed();
            scheduleRepository.save(schedule);

            log.error(
                    "Irrigation {} not found for schedule {}.",
                    irrigationId,
                    scheduleId
            );
            return;
        }

        boolean stopped = pumpSimulator.stopPump(irrigationId);

        if (!stopped) {
            pumpStatusService.recordCommandFailure(
                    schedule.getFarmId(),
                    schedule.getParcelId(),
                    schedule.getUserId(),
                    "Scheduled pump stop command failed."
            );

            log.error(
                    "Pump stop failed for schedule {}. It will be retried.",
                    scheduleId
            );
            return;
        }

        pumpStatusService.confirmStopped(
                schedule.getFarmId(),
                schedule.getParcelId(),
                schedule.getUserId()
        );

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