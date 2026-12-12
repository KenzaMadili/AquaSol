package com.aquasol.farm.parcel;

import java.math.BigDecimal;
import java.time.Instant;

public record ParcelResponse(
        Long id,
        Long farmId,
        String name,
        String location,
        BigDecimal areaHectares,
        Instant createdAt,
        Instant updatedAt) {

    public static ParcelResponse from(Parcel parcel) {
        return new ParcelResponse(
                parcel.getId(),
                parcel.getFarm().getId(),
                parcel.getName(),
                parcel.getLocation(),
                parcel.getAreaHectares(),
                parcel.getCreatedAt(),
                parcel.getUpdatedAt());
    }
}
