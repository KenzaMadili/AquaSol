package com.aquasol.solar.dto;

import java.time.Instant;

public record SolarAvailabilityResponseDTO(String installationId, double producedEnergy,
                                            Double consumedEnergy, Double storedEnergy,
                                            Double availableEnergy, String unit,
                                            Instant periodStart, Instant periodEnd,
                                            String calculationStatus, Instant lastMeasuredAt,
                                            String dataStatus, String dataReason) { }
