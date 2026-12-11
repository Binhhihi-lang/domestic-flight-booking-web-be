package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.security.SecurityUtils;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * Chống leo thang đặc quyền: người thao tác chỉ được cấp / gán những quyền mà chính họ
 * đang có. ADMIN (authority {@code ROLE_ADMIN}) là tập quyền cao nhất nên không bị giới hạn.
 */
@Component
public class RbacAccessGuard {

    private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";

    public boolean isAdmin() {
        return SecurityUtils.hasAuthority(ADMIN_AUTHORITY);
    }

    /** Người thao tác hiện đang giữ role này (qua authority ROLE_x). */
    public boolean actorHoldsRole(Role role) {
        return SecurityUtils.hasAuthority("ROLE_" + role.getName());
    }

    /** Mọi permission đều phải nằm trong tập quyền của người thao tác. */
    public void assertCanGrant(Collection<Permission> permissions) {
        if (isAdmin()) {
            return;
        }
        List<String> missing = permissions.stream()
                .map(Permission::getPermissionKey)
                .filter(key -> !SecurityUtils.hasAuthority(key))
                .sorted()
                .toList();
        if (!missing.isEmpty()) {
            throw new AppException(ErrorCode.ACCESS_DENIED,
                    "Không thể cấp quyền bạn không có: " + String.join(", ", missing));
        }
    }

    /** Gán role cho user: quyền của role phải nằm trong tập quyền của người thao tác; role ADMIN chỉ ADMIN được gán. */
    public void assertCanAssign(Collection<Role> roles) {
        if (isAdmin()) {
            return;
        }
        for (Role role : roles) {
            if ("ADMIN".equals(role.getName())) {
                throw new AppException(ErrorCode.ACCESS_DENIED, "Chỉ ADMIN mới được gán role ADMIN");
            }
            assertCanGrant(role.getPermissions());
        }
    }
}
