
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.entity.IrrigationSchedule;
import com.aquasol.irrigation.enums.IrrigationScheduleStatus;
import com.aquasol.irrigation.repository.IrrigationScheduleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Component
public class IrrigationScheduleScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(IrrigationScheduleScheduler.class);

    private final IrrigationScheduleRepository scheduleRepository;
    private final IrrigationScheduleExecutionService executionService;
    private final Clock clock;

    public IrrigationScheduleScheduler(
            IrrigationScheduleRepository scheduleRepository,
            IrrigationScheduleExecutionService executionService,
            Clock clock) {

        this.scheduleRepository = scheduleRepository;
        this.executionService = executionService;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 5000)
    public void processSchedules() {

        Instant now = Instant.now(clock);

        List<IrrigationSchedule> dueSchedules =
                scheduleRepository.findByStatusAndScheduledAtLessThanEqual(
                        IrrigationScheduleStatus.SCHEDULED,
                        now
                );

        for (IrrigationSchedule schedule : dueSchedules) {
            try {
                executionService.executeSchedule(schedule.getId());
            } catch (Exception exception) {
                log.error(
                        "Could not execute schedule {}.",
                        schedule.getId(),
                        exception
                );
            }
        }

        List<IrrigationSchedule> runningSchedules =
                scheduleRepository.findByStatus(
                        IrrigationScheduleStatus.RUNNING
                );

        for (IrrigationSchedule schedule : runningSchedules) {
            try {
                executionService.completeSchedule(schedule.getId());
            } catch (Exception exception) {
                log.error(
                        "Could not complete schedule {}.",
                        schedule.getId(),
                        exception
                );
            }
        }
    }
}