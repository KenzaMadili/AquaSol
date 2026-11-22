package com.aquasol.irrigation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class StartIrrigationRequest {

    @NotNull(message = "Farm ID is required")
    @Positive(message = "Farm ID must be positive")
    private Long farmId;

    @NotNull(message = "Parcel ID is required")
    @Positive(message = "Parcel ID must be positive")
    private Long parcelId;

    public Long getFarmId() {
        return farmId;
    }

    public void setFarmId(Long farmId) {
        this.farmId = farmId;
    }

    public Long getParcelId() {
        return parcelId;
    }

    public void setParcelId(Long parcelId) {
        this.parcelId = parcelId;
    }
}