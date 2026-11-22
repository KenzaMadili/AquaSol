package com.aquasol.irrigation.dto;

import java.util.List;

public record IrrigationHistoryResponseDTO(
        Long farmId,
        Long parcelId,
        List<IrrigationHistoryItemDTO> operations,
        long totalElements,
        int page,
        int size,
        int totalPages
) {
}