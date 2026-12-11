package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.CreateRoleRequest;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.UpdateRoleRequest;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.BulkResultResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.PermissionResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RoleDetailResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RoleResponse;
import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.repository.PermissionRepository;
import com.example.domesticflightbookingwebbackend.repository.RbacAuditLogRepository;
import com.example.domesticflightbookingwebbackend.repository.RoleRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit test quản trị RBAC: danh mục, CRUD role, gán quyền, khóa quyền. */
@DisplayName("RbacService — Quản trị vai trò và quyền hạn")
class RbacServiceTest {

    private RoleRepository roleRepository;
    private PermissionRepository permissionRepository;
    private UserRepository userRepository;
    private UserDetailsServiceImpl userDetailsService;
    private RbacAccessGuard accessGuard;
    private RbacAuditService auditService;
    private RbacService service;

    @BeforeEach
    void setUp() {
        roleRepository = mock(RoleRepository.class);
        permissionRepository = mock(PermissionRepository.class);
        userRepository = mock(UserRepository.class);
        userDetailsService = mock(UserDetailsServiceImpl.class);
        accessGuard = mock(RbacAccessGuard.class);
        auditService = mock(RbacAuditService.class);
        service = new RbacService(roleRepository, permissionRepository, userRepository,
                userDetailsService, accessGuard, auditService, mock(RbacAuditLogRepository.class));
    }

    // ---------- danh mục ----------

    @Test
    @DisplayName("listRoles: trả về danh sách vai trò sắp xếp tăng dần theo ID")
    void listRoles_khiGoiDanhSach_traVeSapXepTheoId() {
        Role admin = role(1L, "ADMIN", "Quản trị hệ thống", true);
        Role customer = role(2L, "CUSTOMER", "Khách hàng", true);
        when(roleRepository.findAll(Sort.by("id"))).thenReturn(List.of(admin, customer));

        List<RoleResponse> result = service.listRoles();

        assertThat(result).extracting(RoleResponse::name).containsExactly("ADMIN", "CUSTOMER");
        assertThat(result).extracting(RoleResponse::isSystem).containsExactly(true, true);
    }

    @Test
    @DisplayName("listPermissions: lọc theo module và từ khóa không phân biệt chữ hoa/thường")
    void listPermissions_locTheoModuleVaKeyword_traVeKetQuaKhongPhanBietHoaThuong() {
        Permission p1 = permission(1L, "USER_READ", "Xem danh sách người dùng", "USER");
        Permission p2 = permission(2L, "USER_CREATE", "Tạo người dùng mới", "USER");
        Permission p3 = permission(3L, "FLIGHT_READ", "Xem danh sách chuyến bay", "FLIGHT");
        when(permissionRepository.findAll(any(Sort.class))).thenReturn(List.of(p1, p2, p3));

        ListQuery query = new ListQuery();
        query.setKeyword("tạo");

        List<PermissionResponse> result = service.listPermissions(query, "user");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).permissionKey()).isEqualTo("USER_CREATE");
    }

    @Test
    @DisplayName("listPermissions: dùng đúng Sort trong whitelist và fallback về permissionKey ASC nếu field lạ")
    void listPermissions_kiemTraSortWhitelistVaFallback_dungHuongSapXepDung() {
        when(permissionRepository.findAll(any(Sort.class))).thenReturn(List.of());

        ListQuery validSort = new ListQuery();
        validSort.setSort("permission_key,desc");
        ListQuery invalidSort = new ListQuery();
        invalidSort.setSort("id,desc");

        service.listPermissions(validSort, null);
        service.listPermissions(invalidSort, null);

        verify(permissionRepository).findAll(Sort.by(Sort.Direction.DESC, "permissionKey"));
        verify(permissionRepository).findAll(Sort.by(Sort.Direction.ASC, "permissionKey"));
    }

    // ---------- tạo role ----------

    @Test
    @DisplayName("createRole: tạo role tùy biến kèm quyền, kiểm tra guard và ghi audit")
    void createRole_thanhCong() {
        Permission read = permission(10L, "FLIGHT_READ", "Xem chuyến bay", "FLIGHT");
        when(roleRepository.existsByName("TICKET_MANAGER")).thenReturn(false);
        when(permissionRepository.findAllById(anyIterable())).thenReturn(List.of(read));

        RoleDetailResponse result = service.createRole(
                new CreateRoleRequest("ticket_manager", " Quản lý vé ", List.of(10L, 10L)));

        assertThat(result.name()).isEqualTo("TICKET_MANAGER");
        assertThat(result.isSystem()).isFalse();
        assertThat(result.permissions()).extracting(PermissionResponse::permissionKey).containsExactly("FLIGHT_READ");
        verify(accessGuard).assertCanGrant(anyCollection());
        verify(roleRepository).save(any(Role.class));
        verify(auditService).log(eq("ROLE_CREATE"), eq("ROLE"), any(), any());
    }

    @Test
    @DisplayName("createRole: trùng tên → DuplicateResourceException, không lưu")
    void createRole_trungTen_nemDuplicate() {
        when(roleRepository.existsByName("STAFF")).thenReturn(true);

        assertThatThrownBy(() -> service.createRole(new CreateRoleRequest("STAFF", null, null)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(roleRepository, never()).save(any());
    }

    @Test
    @DisplayName("createRole: gán quyền đang bị khóa → lỗi nghiệp vụ")
    void createRole_quyenBiKhoa_nemBusiness() {
        Permission locked = permission(10L, "FLIGHT_READ", "x", "FLIGHT");
        locked.setIsActive(false);
        when(permissionRepository.findAllById(anyIterable())).thenReturn(List.of(locked));

        assertThatThrownBy(() -> service.createRole(new CreateRoleRequest("NEW_ROLE", null, List.of(10L))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("bị khóa");
    }

    @Test
    @DisplayName("createRole: permission_id không tồn tại → lỗi validate 1001")
    void createRole_permissionLa_nemValidation() {
        when(permissionRepository.findAllById(anyIterable())).thenReturn(List.of());

        assertThatThrownBy(() -> service.createRole(new CreateRoleRequest("NEW_ROLE", null, List.of(99L))))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    @DisplayName("createRole: guard từ chối cấp quyền vượt tập quyền của người tạo → 1003, không lưu")
    void createRole_vuotQuyenNguoiTao_biTuChoi() {
        Permission p = permission(10L, "USER_DELETE", "x", "USER");
        when(permissionRepository.findAllById(anyIterable())).thenReturn(List.of(p));
        doThrow(new AppException(ErrorCode.ACCESS_DENIED, "Không thể cấp quyền bạn không có"))
                .when(accessGuard).assertCanGrant(anyCollection());

        assertThatThrownBy(() -> service.createRole(new CreateRoleRequest("NEW_ROLE", null, List.of(10L))))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(roleRepository, never()).save(any());
    }

    // ---------- sửa / xóa role ----------

    @Test
    @DisplayName("updateRole: đổi tên role hệ thống bị chặn")
    void updateRole_doiTenRoleHeThong_biChan() {
        when(roleRepository.findWithPermissionsById(2L))
                .thenReturn(Optional.of(role(2L, "STAFF", "Nhân viên", true)));

        assertThatThrownBy(() -> service.updateRole(2L, new UpdateRoleRequest("OPERATOR", null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("hệ thống");
        verify(roleRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateRole: role hệ thống vẫn được sửa mô tả")
    void updateRole_suaMoTaRoleHeThong_thanhCong() {
        Role staff = role(2L, "STAFF", "Cũ", true);
        when(roleRepository.findWithPermissionsById(2L)).thenReturn(Optional.of(staff));

        RoleDetailResponse result = service.updateRole(2L, new UpdateRoleRequest(null, "Mô tả mới"));

        assertThat(result.description()).isEqualTo("Mô tả mới");
        assertThat(result.name()).isEqualTo("STAFF");
    }

    @Test
    @DisplayName("updateRole: đổi tên role tùy biến sang tên đã tồn tại → Duplicate")
    void updateRole_trungTen_nemDuplicate() {
        when(roleRepository.findWithPermissionsById(7L)).thenReturn(Optional.of(role(7L, "OLD_NAME", null, false)));
        when(roleRepository.existsByName("STAFF")).thenReturn(true);

        assertThatThrownBy(() -> service.updateRole(7L, new UpdateRoleRequest("STAFF", null)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @DisplayName("deleteRole: không xóa role hệ thống")
    void deleteRole_roleHeThong_biChan() {
        when(roleRepository.findWithPermissionsById(1L)).thenReturn(Optional.of(role(1L, "ADMIN", null, true)));

        assertThatThrownBy(() -> service.deleteRole(1L)).isInstanceOf(BusinessException.class);
        verify(roleRepository, never()).delete(any());
    }

    @Test
    @DisplayName("deleteRole: không xóa role đang có người dùng")
    void deleteRole_conNguoiDung_biChan() {
        when(roleRepository.findWithPermissionsById(7L)).thenReturn(Optional.of(role(7L, "CUSTOM", null, false)));
        when(userRepository.countByRoleId(7L)).thenReturn(3L);

        assertThatThrownBy(() -> service.deleteRole(7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("3");
        verify(roleRepository, never()).delete(any());
    }

    @Test
    @DisplayName("deleteRole: xóa role tùy biến rỗng người dùng và ghi audit")
    void deleteRole_thanhCong() {
        Role custom = role(7L, "CUSTOM", null, false);
        when(roleRepository.findWithPermissionsById(7L)).thenReturn(Optional.of(custom));
        when(userRepository.countByRoleId(7L)).thenReturn(0L);

        service.deleteRole(7L);

        verify(roleRepository).delete(custom);
        verify(auditService).log(eq("ROLE_DELETE"), eq("ROLE"), eq(7L), any());
    }

    // ---------- gán quyền cho role ----------

    @Test
    @DisplayName("setRolePermissions: role ADMIN bất biến")
    void setRolePermissions_roleAdmin_biChan() {
        when(roleRepository.findWithPermissionsById(1L)).thenReturn(Optional.of(role(1L, "ADMIN", null, true)));

        assertThatThrownBy(() -> service.setRolePermissions(1L, List.of()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ADMIN");
    }

    @Test
    @DisplayName("setRolePermissions: người không phải ADMIN không được tự sửa role mình đang giữ")
    void setRolePermissions_tuSuaRoleDangGiu_biTuChoi() {
        Role manager = role(7L, "MANAGER", null, false);
        when(roleRepository.findWithPermissionsById(7L)).thenReturn(Optional.of(manager));
        when(accessGuard.isAdmin()).thenReturn(false);
        when(accessGuard.actorHoldsRole(manager)).thenReturn(true);

        assertThatThrownBy(() -> service.setRolePermissions(7L, List.of(10L)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(roleRepository, never()).save(any());
    }

    @Test
    @DisplayName("setRolePermissions: đồng bộ quyền → xóa cache mọi user của role và ghi added/removed")
    void setRolePermissions_thanhCong_evictVaAudit() {
        Permission oldP = permission(10L, "FLIGHT_READ", "x", "FLIGHT");
        Permission newP = permission(11L, "FLIGHT_CREATE", "y", "FLIGHT");
        Role custom = role(7L, "CUSTOM", null, false);
        custom.setPermissions(new HashSet<>(List.of(oldP)));
        when(roleRepository.findWithPermissionsById(7L)).thenReturn(Optional.of(custom));
        when(permissionRepository.findAllById(anyIterable())).thenReturn(List.of(newP));
        when(userRepository.findIdsByRoleId(7L)).thenReturn(List.of(100L, 101L));

        RoleDetailResponse result = service.setRolePermissions(7L, List.of(11L));

        assertThat(result.permissions()).extracting(PermissionResponse::permissionKey).containsExactly("FLIGHT_CREATE");
        verify(userDetailsService).forceLogout(eq(List.of(100L, 101L)), any());
        verify(auditService).log(eq("ROLE_PERMISSIONS_CHANGE"), eq("ROLE"), eq(7L),
                org.mockito.ArgumentMatchers.contains("added=[FLIGHT_CREATE]"));
    }

    @Test
    @DisplayName("setRolePermissions: không thay đổi gì → không lưu, không xóa cache, không audit")
    void setRolePermissions_khongDoi_khongLam() {
        Permission p = permission(10L, "FLIGHT_READ", "x", "FLIGHT");
        Role custom = role(7L, "CUSTOM", null, false);
        custom.setPermissions(new HashSet<>(List.of(p)));
        when(roleRepository.findWithPermissionsById(7L)).thenReturn(Optional.of(custom));
        when(permissionRepository.findAllById(anyIterable())).thenReturn(List.of(p));

        service.setRolePermissions(7L, List.of(10L));

        verify(roleRepository, never()).save(any());
        verify(auditService, never()).log(any(), any(), any(), any());
    }

    // ---------- khóa quyền ----------

    @Test
    @DisplayName("setPermissionActive: không khóa quyền hệ thống")
    void setPermissionActive_quyenHeThong_biChan() {
        Permission sys = permission(1L, "ROLE_READ", "x", "RBAC");
        sys.setIsSystem(true);
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(sys));

        assertThatThrownBy(() -> service.setPermissionActive(1L, false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("hệ thống");
        assertThat(sys.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("setPermissionActive: khóa quyền thường → xóa cache user liên quan + audit")
    void setPermissionActive_khoaQuyen_evictVaAudit() {
        Permission p = permission(5L, "FLIGHT_DELETE", "x", "FLIGHT");
        when(permissionRepository.findById(5L)).thenReturn(Optional.of(p));
        when(userRepository.findIdsByPermissionIds(List.of(5L))).thenReturn(List.of(1L, 2L, 3L));

        PermissionResponse resp = service.setPermissionActive(5L, false);

        assertThat(resp.isActive()).isFalse();
        verify(userDetailsService).forceLogout(eq(List.of(1L, 2L, 3L)), any());
        verify(auditService).log("PERMISSION_LOCK", "PERMISSION", 5L, "key=FLIGHT_DELETE");
    }

    @Test
    @DisplayName("setRoleActive: không khóa role hệ thống")
    void setRoleActive_roleHeThong_biChan() {
        Role admin = role(1L, "ADMIN", "x", true);
        when(roleRepository.findWithPermissionsById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.setRoleActive(1L, false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("hệ thống");
        assertThat(admin.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("setRoleActive: khóa role tùy biến → forceLogout mọi user thuộc role + audit ROLE_LOCK")
    void setRoleActive_khoaRole_forceLogoutVaAudit() {
        Role custom = role(7L, "TICKET_MANAGER", "x", false);
        when(roleRepository.findWithPermissionsById(7L)).thenReturn(Optional.of(custom));
        when(userRepository.findIdsByRoleId(7L)).thenReturn(List.of(10L, 11L));

        RoleResponse resp = service.setRoleActive(7L, false);

        assertThat(resp.isActive()).isFalse();
        verify(userDetailsService).forceLogout(eq(List.of(10L, 11L)), any());
        verify(auditService).log("ROLE_LOCK", "ROLE", 7L, "name=TICKET_MANAGER");
    }

    @Test
    @DisplayName("bulkSetRoleActive: trả kết quả từng id (tùy biến thành công, hệ thống lỗi)")
    void bulkSetRoleActive_ketQuaTungId() {
        Role custom = role(7L, "TICKET_MANAGER", "x", false);
        Role sys = role(1L, "ADMIN", "x", true);
        when(roleRepository.findWithPermissionsById(7L)).thenReturn(Optional.of(custom));
        when(roleRepository.findWithPermissionsById(1L)).thenReturn(Optional.of(sys));

        BulkResultResponse result = service.bulkSetRoleActive(List.of(7L, 1L), false);

        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failedCount()).isEqualTo(1);
        assertThat(custom.getIsActive()).isFalse();
        assertThat(sys.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("bulkSetPermissionActive: trả kết quả từng id (thành công / hệ thống / không tồn tại)")
    void bulkSetPermissionActive_ketQuaTungId() {
        Permission ok = permission(5L, "FLIGHT_DELETE", "x", "FLIGHT");
        Permission sys = permission(1L, "ROLE_READ", "x", "RBAC");
        sys.setIsSystem(true);
        when(permissionRepository.findById(5L)).thenReturn(Optional.of(ok));
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(sys));
        when(permissionRepository.findById(404L)).thenReturn(Optional.empty());

        BulkResultResponse result = service.bulkSetPermissionActive(List.of(5L, 1L, 404L), false);

        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failedCount()).isEqualTo(2);
        assertThat(ok.getIsActive()).isFalse();
        assertThat(sys.getIsActive()).isTrue();
    }

    // ---------- helpers ----------

    private Role role(Long id, String name, String description, boolean system) {
        Role r = new Role();
        r.setId(id);
        r.setName(name);
        r.setDescription(description);
        r.setIsSystem(system);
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
