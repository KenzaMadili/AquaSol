package com.aquasol.water.reservoir;

import jakarta.validation.constraints.DecimalMin;

public record ConfigureReservoirRequest(
        @DecimalMin(value = "0.000001", message = "La capacité doit être positive.") double capacityLiters,
        @DecimalMin(value = "0", message = "La réserve de sécurité ne peut pas être négative.") double safetyReserveLiters) {}
