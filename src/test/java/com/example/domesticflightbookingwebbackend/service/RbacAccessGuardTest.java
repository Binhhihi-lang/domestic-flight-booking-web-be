package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("RbacAccessGuard — Chống leo thang đặc quyền")
class RbacAccessGuardTest {

    private final RbacAccessGuard guard = new RbacAccessGuard();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void actorWith(String... authorities) {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("actor", "n/a", authorities));
    }

    private Permission perm(String key) {
        Permission p = new Permission();
        p.setPermissionKey(key);
        return p;
    }

    private Role role(String name, String... keys) {
        Role r = new Role();
        r.setName(name);
        r.setPermissions(new HashSet<>(java.util.Arrays.stream(keys).map(this::perm).toList()));
        return r;
    }

    @Test
    @DisplayName("ADMIN cấp quyền bất kỳ")
    void admin_capQuyenBatKy_duocPhep() {
        actorWith("ROLE_ADMIN");
        assertThatCode(() -> guard.assertCanGrant(List.of(perm("USER_DELETE")))).doesNotThrowAnyException();
        assertThatCode(() -> guard.assertCanAssign(List.of(role("ADMIN", "USER_DELETE")))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Người không phải ADMIN chỉ cấp được quyền mình đang có")
    void nonAdmin_capQuyenKhongCo_biTuChoi() {
        actorWith("ROLE_MANAGER", "FLIGHT_READ");
        assertThatCode(() -> guard.assertCanGrant(List.of(perm("FLIGHT_READ")))).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.assertCanGrant(List.of(perm("FLIGHT_READ"), perm("USER_DELETE"))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("USER_DELETE");
    }

    @Test
    @DisplayName("Người không phải ADMIN không được gán role ADMIN dù có đủ quyền")
    void nonAdmin_ganRoleAdmin_biTuChoi() {
        actorWith("ROLE_MANAGER", "USER_DELETE");
        assertThatThrownBy(() -> guard.assertCanAssign(List.of(role("ADMIN", "USER_DELETE"))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("ADMIN");
    }

    @Test
    @DisplayName("Gán role: quyền của role phải nằm trong tập quyền người gán")
    void nonAdmin_ganRoleVuotQuyen_biTuChoi() {
        actorWith("ROLE_MANAGER", "FLIGHT_READ");
        assertThatCode(() -> guard.assertCanAssign(List.of(role("VIEWER", "FLIGHT_READ")))).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.assertCanAssign(List.of(role("OPS", "FLIGHT_READ", "FLIGHT_DELETE"))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("FLIGHT_DELETE");
    }

    @Test
    @DisplayName("actorHoldsRole nhận diện role mình đang giữ qua authority ROLE_x")
    void actorHoldsRole_theoAuthority() {
        actorWith("ROLE_MANAGER");
        org.assertj.core.api.Assertions.assertThat(guard.actorHoldsRole(role("MANAGER"))).isTrue();
        org.assertj.core.api.Assertions.assertThat(guard.actorHoldsRole(role("OTHER"))).isFalse();
    }
}
