package com.aquasol.notification.farm;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Seul l identifiant nous interesse dans la reponse du Farm Service. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FarmSummaryDTO(Long id) {
}
