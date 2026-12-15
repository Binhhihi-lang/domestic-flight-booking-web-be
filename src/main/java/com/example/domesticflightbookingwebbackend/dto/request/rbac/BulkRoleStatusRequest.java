package com.example.domesticflightbookingwebbackend.dto.request.rbac;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** PATCH /roles/bulk/status */
public record BulkRoleStatusRequest(
        @NotEmpty(message = "Phải chọn ít nhất một role")
        @Size(max = 100, message = "Tối đa 100 role mỗi lần")
        List<Long> ids,

        @NotNull(message = "is_active không được để trống")
        Boolean isActive
) {
}
