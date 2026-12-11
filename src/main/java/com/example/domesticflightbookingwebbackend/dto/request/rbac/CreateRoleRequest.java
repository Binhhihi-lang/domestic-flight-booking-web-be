package com.example.domesticflightbookingwebbackend.dto.request.rbac;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** POST /roles — tên role viết hoa, dùng gạch dưới (vd. TICKET_MANAGER). */
public record CreateRoleRequest(

        @NotBlank(message = "Tên role không được để trống")
        @Pattern(regexp = "^[A-Z][A-Z0-9_]{2,49}$",
                message = "Tên role 3-50 ký tự, chỉ gồm A-Z, 0-9, gạch dưới, bắt đầu bằng chữ")
        String name,

        @Size(max = 255, message = "Mô tả tối đa 255 ký tự")
        String description,

        /** Quyền gán ngay khi tạo; không gửi = role rỗng. */
        List<Long> permissionIds
) {
}
