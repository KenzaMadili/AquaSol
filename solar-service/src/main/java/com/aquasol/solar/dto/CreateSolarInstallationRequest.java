package com.aquasol.solar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateSolarInstallationRequest(
        @NotBlank(message = "installationId is required")
        @Size(max = 120, message = "installationId must not exceed 120 characters")
        String installationId,

        @NotNull(message = "farmId is required")
        @Positive(message = "farmId must be positive")
        Long farmId
) {
}