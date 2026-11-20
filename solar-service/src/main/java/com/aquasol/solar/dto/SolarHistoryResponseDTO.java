package com.aquasol.solar.dto;

import java.util.List;

public record SolarHistoryResponseDTO(String installationId, List<SolarHistoryItemDTO> measurements,
                                     long totalElements, int page, int size, int totalPages) {
    public SolarHistoryResponseDTO { measurements = List.copyOf(measurements); }
}
