
package com.aquasol.irrigation.service;

import com.aquasol.irrigation.dto.ScheduleIrrigationRequestDTO;
import com.aquasol.irrigation.entity.IrrigationSchedule;
import com.aquasol.irrigation.enums.IrrigationScheduleStatus;
import com.aquasol.irrigation.enums.IrrigationStatus;
import com.aquasol.irrigation.repository.IrrigationRepository;
import com.aquasol.irrigation.repository.IrrigationScheduleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class IrrigationScheduleService {

    private final IrrigationScheduleRepository scheduleRepository;
    private final IrrigationRepository irrigationRepository;
    private final FarmServiceClient farmServiceClient;
    private final Clock clock;

    public IrrigationScheduleService(
            IrrigationScheduleRepository scheduleRepository,
            IrrigationRepository irrigationRepository,
            FarmServiceClient farmServiceClient,
            Clock clock) {
        this.scheduleRepository = scheduleRepository;
        this.irrigationRepository = irrigationRepository;
        this.farmServiceClient = farmServiceClient;
        this.clock = clock;
    }

    private SoilEffect soilEffect;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setSoilEffect(SoilEffect soilEffect) { this.soilEffect = soilEffect; }

    @Transactional
    public IrrigationSchedule createSchedule(
            ScheduleIrrigationRequestDTO request,
            Long userId,
            String authorizationHeader) {

        Instant now = Instant.now(clock);

        if (!request.scheduledAt().isAfter(now)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Scheduled date must be in the future."
            );
        }

        farmServiceClient.verifyParcelOwnership(
                request.farmId(),
                request.parcelId(),
                authorizationHeader
        );

        boolean irrigationRunning =
                irrigationRepository.existsByParcelIdAndStatus(
                        request.parcelId(),
                        IrrigationStatus.RUNNING
                );

        if (irrigationRunning) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An irrigation is already running for this parcel."
            );
        }

        List<IrrigationSchedule> existingSchedules =
                scheduleRepository.findByParcelIdAndStatusIn(
                        request.parcelId(),
                        List.of(
                                IrrigationScheduleStatus.SCHEDULED,
                                IrrigationScheduleStatus.RUNNING
                        )
                );

        Instant requestedEnd = request.scheduledAt()
                .plusSeconds(request.durationMinutes() * 60L);

        boolean conflict = existingSchedules.stream().anyMatch(existing -> {

            Instant existingStart = existing.getStartedAt() != null
                    ? existing.getStartedAt()
                    : existing.getScheduledAt();

            Instant existingEnd = existingStart.plusSeconds(
                    existing.getDurationMinutes() * 60L
            );

            return request.scheduledAt().isBefore(existingEnd)
                    && existingStart.isBefore(requestedEnd);
        });

        if (conflict) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An incompatible irrigation schedule already exists for this parcel."
            );
        }

        IrrigationSchedule schedule = new IrrigationSchedule(
                request.farmId(),
                request.parcelId(),
                userId,
                request.scheduledAt(),
                request.durationMinutes()
        );
        // Calculee maintenant, car l'arrosage programme demarrera sans le jeton de l'utilisateur
        if (soilEffect != null) {
            schedule.setSoilGainPercentPerHour(
                    soilEffect.forParcel(request.farmId(), request.parcelId(), authorizationHeader));
        }

        return scheduleRepository.save(schedule);
    }

    @Transactional(readOnly = true)
    public IrrigationSchedule getSchedule(Long scheduleId, Long userId) {

        return scheduleRepository.findByIdAndUserId(scheduleId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Irrigation schedule not found."
                ));
    }

    @Transactional(readOnly = true)
    public List<IrrigationSchedule> getSchedulesByParcel(
            Long parcelId,
            Long userId) {

        return scheduleRepository
                .findByParcelIdAndUserIdOrderByScheduledAtDesc(
                        parcelId,
                        userId
                );
    }

    @Transactional
    public IrrigationSchedule cancelSchedule(
            Long scheduleId,
            Long userId) {

        IrrigationSchedule schedule = scheduleRepository
                .findByIdAndUserId(scheduleId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Irrigation schedule not found."
                ));

        if (schedule.getStatus() != IrrigationScheduleStatus.SCHEDULED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only a scheduled irrigation can be cancelled."
            );
        }

        schedule.cancel();

        return scheduleRepository.save(schedule);
    }
}