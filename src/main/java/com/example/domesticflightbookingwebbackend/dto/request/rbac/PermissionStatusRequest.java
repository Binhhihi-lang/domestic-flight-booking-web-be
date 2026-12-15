package com.example.domesticflightbookingwebbackend.dto.request.rbac;

import jakarta.validation.constraints.NotNull;

/** PATCH /permissions/{id}/status */
public record PermissionStatusRequest(@NotNull(message = "is_active không được để trống") Boolean isActive) {
}
