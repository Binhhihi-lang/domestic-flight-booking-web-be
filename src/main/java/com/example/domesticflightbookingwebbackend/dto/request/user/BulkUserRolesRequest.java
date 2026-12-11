package com.example.domesticflightbookingwebbackend.dto.request.user;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * PATCH /users/bulk/roles.
 * {@code mode}: ADD (thêm vào role hiện có) | REMOVE (gỡ bớt) | REPLACE (thay toàn bộ); mặc định ADD.
 */
public record BulkUserRolesRequest(
        @NotEmpty(message = "Phải chọn ít nhất một người dùng")
        @Size(max = 100, message = "Tối đa 100 người dùng mỗi lần")
        List<Long> ids,

        @NotEmpty(message = "Phải chọn ít nhất một role")
        List<String> roles,

        String mode
) {
}
