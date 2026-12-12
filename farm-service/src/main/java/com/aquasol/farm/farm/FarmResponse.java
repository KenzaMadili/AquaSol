package com.aquasol.farm.farm;

import java.math.BigDecimal;
import java.time.Instant;

public record FarmResponse(
        Long id,
        String name,
        String location,
        BigDecimal areaHectares,
        Long ownerId,
        Instant createdAt,
        Instant updatedAt) {

    public static FarmResponse from(Farm farm) {
        return new FarmResponse(
                farm.getId(),
                farm.getName(),
                farm.getLocation(),
                farm.getAreaHectares(),
                farm.getOwnerId(),
                farm.getCreatedAt(),
                farm.getUpdatedAt());
    }
}
