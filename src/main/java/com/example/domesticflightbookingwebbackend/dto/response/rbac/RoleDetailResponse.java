package com.example.domesticflightbookingwebbackend.dto.response.rbac;

import java.util.List;

/** Chi tiết role kèm danh sách permission và số user đang giữ role. */
public record RoleDetailResponse(Long id, String name, String description, Boolean isSystem, Boolean isActive,
                                 long userCount, List<PermissionResponse> permissions) {
}
