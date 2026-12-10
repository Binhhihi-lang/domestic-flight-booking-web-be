package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.PermissionResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RoleResponse;
import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.repository.PermissionRepository;
import com.example.domesticflightbookingwebbackend.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit test dịch vụ đọc danh mục Role và Permission (RBAC read-only). */
@DisplayName("RbacService — Đọc danh mục vai trò và quyền hạn RBAC")
class RbacServiceTest {

    private RoleRepository roleRepository;
    private PermissionRepository permissionRepository;
    private RbacService service;

    @BeforeEach
    void setUp() {
        roleRepository = mock(RoleRepository.class);
        permissionRepository = mock(PermissionRepository.class);
        service = new RbacService(roleRepository, permissionRepository);
    }

    @Test
    @DisplayName("listRoles: trả về danh sách vai trò sắp xếp tăng dần theo ID")
    void listRoles_khiGoiDanhSach_traVeSapXepTheoId() {
        // Arrange
        Role admin = role(1L, "ADMIN", "Quản trị hệ thống");
        Role customer = role(2L, "CUSTOMER", "Khách hàng");
        when(roleRepository.findAll(Sort.by("id"))).thenReturn(List.of(admin, customer));

        // Act
        List<RoleResponse> result = service.listRoles();

        // Assert
        assertThat(result).hasSize(2);
        assertThat(result).extracting(RoleResponse::name).containsExactly("ADMIN", "CUSTOMER");
        verify(roleRepository).findAll(Sort.by("id"));
    }

    @Test
    @DisplayName("listPermissions: lọc theo module và từ khóa không phân biệt chữ hoa/thường")
    void listPermissions_locTheoModuleVaKeyword_traVeKetQuaKhongPhanBietHoaThuong() {
        // Arrange
        Permission p1 = permission(1L, "USER_READ", "Xem danh sách người dùng", "USER");
        Permission p2 = permission(2L, "USER_CREATE", "Tạo người dùng mới", "USER");
        Permission p3 = permission(3L, "FLIGHT_READ", "Xem danh sách chuyến bay", "FLIGHT");
        when(permissionRepository.findAll(any(Sort.class))).thenReturn(List.of(p1, p2, p3));

        ListQuery query = new ListQuery();
        query.setKeyword("tạo");

        // Act
        List<PermissionResponse> result = service.listPermissions(query, "user");

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0).permissionKey()).isEqualTo("USER_CREATE");
    }

    @Test
    @DisplayName("listPermissions: dùng đúng Sort trong whitelist và fallback về permissionKey ASC nếu field lạ")
    void listPermissions_kiemTraSortWhitelistVaFallback_dungHuongSapXepDung() {
        // Arrange
        when(permissionRepository.findAll(any(Sort.class))).thenReturn(List.of());

        ListQuery validSort = new ListQuery();
        validSort.setSort("permission_key,desc");

        ListQuery invalidSort = new ListQuery();
        invalidSort.setSort("id,desc");

        // Act
        service.listPermissions(validSort, null);
        service.listPermissions(invalidSort, null);

        // Assert
        verify(permissionRepository).findAll(Sort.by(Sort.Direction.DESC, "permissionKey"));
        verify(permissionRepository).findAll(Sort.by(Sort.Direction.ASC, "permissionKey"));
    }

    private Role role(Long id, String name, String description) {
        Role r = new Role();
        r.setId(id);
        r.setName(name);
        r.setDescription(description);
        return r;
    }

    private Permission permission(Long id, String key, String description, String module) {
        Permission p = new Permission();
        p.setId(id);
        p.setPermissionKey(key);
        p.setDescription(description);
        p.setModule(module);
        return p;
    }
}
