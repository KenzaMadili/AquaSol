package com.aquasol.dashboard.api;

import java.time.Instant;

public record ServiceHealthDTO(String service, String status, Instant checkedAt) {}
