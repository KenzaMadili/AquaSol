package com.aquasol.water.consumption;

import java.time.Instant;

public record IrrigationConsumptionEvent(Long irrigationId, Long farmId, Instant startedAt, Instant stoppedAt) { }
