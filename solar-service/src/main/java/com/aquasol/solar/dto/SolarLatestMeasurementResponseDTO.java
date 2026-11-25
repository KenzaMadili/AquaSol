package com.aquasol.solar.dto;

import com.aquasol.solar.measurement.MeasurementType;

import java.time.Instant;

public record SolarLatestMeasurementResponseDTO(String measurementId, String installationId, double value,
                                                 MeasurementType measurementType, String unit,
                                                 Instant measuredAt, String eventId) { }
