package com.aquasol.farm.crop;

import java.time.Instant;
import java.time.LocalDate;

public record ParcelCropResponse(
        Long id,
        Long parcelId,
        String cropName,
        LocalDate plantingDate,
        LocalDate expectedHarvestDate,
        CropStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static ParcelCropResponse from(ParcelCrop crop) {
        return new ParcelCropResponse(
                crop.getId(),
                crop.getParcel().getId(),
                crop.getCropName(),
                crop.getPlantingDate(),
                crop.getExpectedHarvestDate(),
                crop.getStatus(),
                crop.getCreatedAt(),
                crop.getUpdatedAt());
    }
}
