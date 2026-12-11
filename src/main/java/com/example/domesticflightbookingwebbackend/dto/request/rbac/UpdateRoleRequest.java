package com.example.domesticflightbookingwebbackend.dto.request.rbac;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** PUT /roles/{id} — field null = giữ nguyên. Role hệ thống không được đổi tên. */
public record UpdateRoleRequest(

        @Pattern(regexp = "^[A-Z][A-Z0-9_]{2,49}$",
                message = "Tên role 3-50 ký tự, chỉ gồm A-Z, 0-9, gạch dưới, bắt đầu bằng chữ")
        String name,

        @Size(max = 255, message = "Mô tả tối đa 255 ký tự")
        String description
) {
}
