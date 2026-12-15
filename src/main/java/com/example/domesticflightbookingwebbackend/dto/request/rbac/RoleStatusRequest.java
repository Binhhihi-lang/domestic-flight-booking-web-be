package com.example.domesticflightbookingwebbackend.dto.request.rbac;

import jakarta.validation.constraints.NotNull;

/** PATCH /roles/{id}/status */
public record RoleStatusRequest(@NotNull(message = "is_active không được để trống") Boolean isActive) {
}
