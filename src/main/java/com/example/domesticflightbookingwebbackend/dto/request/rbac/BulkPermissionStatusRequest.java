package com.example.domesticflightbookingwebbackend.dto.request.rbac;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** PATCH /permissions/bulk/status */
public record BulkPermissionStatusRequest(
        @NotEmpty(message = "Phải chọn ít nhất một quyền")
        @Size(max = 100, message = "Tối đa 100 quyền mỗi lần")
        List<Long> ids,

        @NotNull(message = "is_active không được để trống")
        Boolean isActive
) {
}
