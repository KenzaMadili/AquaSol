package com.aquasol.dashboard.client;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Installation solaire appartenant a une ferme de l'utilisateur. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SolarInstallationDTO(String installationId, Long farmId, Instant firstSeenAt) {
}
