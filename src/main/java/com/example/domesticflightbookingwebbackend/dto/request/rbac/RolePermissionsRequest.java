package com.example.domesticflightbookingwebbackend.dto.request.rbac;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** PUT /roles/{id}/permissions — đồng bộ: tập gửi lên thay thế toàn bộ quyền hiện có của role. */
public record RolePermissionsRequest(
        @NotNull(message = "Phải gửi danh sách permission_ids (có thể rỗng)")
        List<Long> permissionIds
) {
}
