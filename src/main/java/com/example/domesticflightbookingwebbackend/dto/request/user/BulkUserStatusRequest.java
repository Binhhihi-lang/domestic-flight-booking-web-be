package com.example.domesticflightbookingwebbackend.dto.request.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** PATCH /users/bulk/status */
public record BulkUserStatusRequest(
        @NotEmpty(message = "Phải chọn ít nhất một người dùng")
        @Size(max = 100, message = "Tối đa 100 người dùng mỗi lần")
        List<Long> ids,

        @NotBlank(message = "status không được để trống")
        String status
) {
}
