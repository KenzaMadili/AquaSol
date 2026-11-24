package com.aquasol.dashboard.client;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Page d'historique renvoyee par Irrigation Service. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record IrrigationHistoryPageDTO(Long farmId, Long parcelId, List<IrrigationOperationDTO> operations,
                                       long totalElements, int page, int size, int totalPages) {
}
