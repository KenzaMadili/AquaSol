package com.aquasol.solar.dto;

import java.time.Instant;

public record SolarInstallationResponseDTO(String installationId, Instant firstSeenAt) { }
