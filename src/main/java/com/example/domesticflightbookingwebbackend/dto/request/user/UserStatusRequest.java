package com.example.domesticflightbookingwebbackend.dto.request.user;

import jakarta.validation.constraints.NotBlank;

/** PATCH /users/{id}/status — ACTIVE | INACTIVE. */
public record UserStatusRequest(@NotBlank(message = "status không được để trống") String status) {
}
