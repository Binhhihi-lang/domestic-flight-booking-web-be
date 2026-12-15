package com.example.domesticflightbookingwebbackend.mapper;

import com.example.domesticflightbookingwebbackend.dto.response.auth.AuthenticatedUserResponse;
import com.example.domesticflightbookingwebbackend.dto.response.auth.UserResponse;
import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Chuyển {@link User} (DB v0.4: {@code is_active} + {@code role_id}) sang DTO
 * theo hợp đồng API v0.2 ({@code status} chuỗi ACTIVE/INACTIVE + {@code roles} mảng).
 */
@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getAvatarUrl(),
                toStatus(user),
                toRoleNames(user),
                user.getCreatedAt()
        );
    }

    public AuthenticatedUserResponse toAuthenticatedResponse(User user, List<String> permissions) {
        return new AuthenticatedUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getAvatarUrl(),
                toStatus(user),
                toActiveRoleNames(user),
                permissions
        );
    }

    private String toStatus(User user) {
        return Boolean.TRUE.equals(user.getIsActive()) ? "ACTIVE" : "INACTIVE";
    }

    private List<String> toRoleNames(User user) {
        return user.getRoleNames();
    }

    /** Role đang bị khóa không có hiệu lực nên không trả về phiên đăng nhập. */
    private List<String> toActiveRoleNames(User user) {
        if (user.getRoles() == null) {
            return List.of();
        }
        return user.getRoles().stream()
                .filter(role -> !Boolean.FALSE.equals(role.getIsActive()))
                .map(Role::getName)
                .sorted()
                .toList();
    }

    /** Danh sách permission_key đang hiệu lực (hợp các role đang mở, bỏ quyền đang khóa) — dùng cho response login. */
    public List<String> extractPermissionKeys(User user) {
        if (user.getRoles() == null) {
            return List.of();
        }
        return user.getRoles().stream()
                .filter(role -> Boolean.TRUE.equals(role.getIsActive()))
                .filter(role -> role.getPermissions() != null)
                .flatMap(role -> role.getPermissions().stream())
                .filter(p -> Boolean.TRUE.equals(p.getIsActive()))
                .map(Permission::getPermissionKey)
                .distinct()
                .sorted()
                .toList();
    }
}
