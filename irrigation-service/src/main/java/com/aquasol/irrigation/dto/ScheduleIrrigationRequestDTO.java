
package com.aquasol.irrigation.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;

public record ScheduleIrrigationRequestDTO(

        @NotNull(message = "Farm ID is required.")
        @Positive(message = "Farm ID must be positive.")
        Long farmId,

        @NotNull(message = "Parcel ID is required.")
        @Positive(message = "Parcel ID must be positive.")
        Long parcelId,

        @NotNull(message = "Scheduled date is required.")
        @Future(message = "Scheduled date must be in the future.")
        Instant scheduledAt,

        @NotNull(message = "Duration is required.")
        @Positive(message = "Duration must be greater than zero.")
        Integer durationMinutes

) {
}