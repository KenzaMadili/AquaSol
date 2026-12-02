package com.aquasol.water.reservoir;

import jakarta.validation.constraints.NotNull;

public record AssociateReservoirRequest(@NotNull Long farmId) {}
