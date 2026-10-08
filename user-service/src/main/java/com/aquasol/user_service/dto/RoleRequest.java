package com.aquasol.user_service.dto;

import com.aquasol.user_service.entity.Role;
import jakarta.validation.constraints.NotNull;

public record RoleRequest(@NotNull Role role) {
}