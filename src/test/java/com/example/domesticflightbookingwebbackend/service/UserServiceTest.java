package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.request.user.CreateUserRequest;
import com.example.domesticflightbookingwebbackend.dto.request.user.UpdateUserRequest;
import com.example.domesticflightbookingwebbackend.dto.response.auth.UserResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.BulkResultResponse;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.mapper.UserMapper;
import com.example.domesticflightbookingwebbackend.repository.RoleRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.RefreshTokenRepository;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Quản trị user: xóa mềm, nhiều role, khóa/mở khóa và PATCH hàng loạt. */
@DisplayName("UserService — Quản trị người dùng (nhiều role, khóa, bulk)")
class UserServiceTest {

    private static final Long ACTOR = 1L;

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private UserDetailsServiceImpl userDetailsService;
    private RbacAccessGuard accessGuard;
    private RbacAuditService auditService;
    private UserService service;

    private final Role customerRole = role(3L, "CUSTOMER");
    private final Role staffRole = role(2L, "STAFF");
    private final Role adminRole = role(1L, "ADMIN");

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        userDetailsService = mock(UserDetailsServiceImpl.class);
        accessGuard = mock(RbacAccessGuard.class);
        auditService = mock(RbacAuditService.class);
        service = new UserService(
                userRepository,
                roleRepository,
                mock(PasswordEncoder.class),
                new UserMapper(),
                userDetailsService,
                mock(RefreshTokenRepository.class),
                accessGuard,
                auditService);
        when(roleRepository.findByName("CUSTOMER")).thenReturn(Optional.of(customerRole));
    }

    private Role role(Long id, String name) {
        Role r = new Role();
        r.setId(id);
        r.setName(name);
        return r;
    }

    private User user(Long id, Role... roles) {
        User u = new User();
        u.setId(id);
        u.setEmail("u" + id + "@example.com");
        u.getRoles().addAll(List.of(roles));
        u.setIsActive(true);
        u.setIsDeleted(false);
        return u;
    }

    // ---------- xóa mềm ----------

    @Test
    @DisplayName("delete: từ chối xóa mềm tài khoản có vai trò ADMIN (lỗi nghiệp vụ 1006)")
    void delete_taiKhoanAdmin_nem1006VaKhongLuu() {
        when(userRepository.findById(9L)).thenReturn(Optional.of(user(9L, adminRole)));

        assertThatThrownBy(() -> service.delete(9L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ADMIN");

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("delete: cho phép xóa mềm user nhiều role không chứa ADMIN")
    void delete_nhieuRoleKhongAdmin_xoaMemThanhCong() {
        User staff = user(9L, staffRole, customerRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(staff));

        service.delete(9L);

        assertThat(staff.getIsDeleted()).isTrue();
        assertThat(staff.getIsActive()).isFalse();
        verify(userRepository).save(staff);
    }

    // ---------- tạo / sửa nhiều role ----------

    @Test
    @DisplayName("create: gán đồng thời nhiều role, chuẩn hóa chữ hoa và ghi audit")
    void create_nhieuRole_luuDuHaiRole() {
        when(userRepository.existsByEmailAndIsDeletedFalse("a@x.com")).thenReturn(false);
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(staffRole, customerRole));

        UserResponse resp = service.create(new CreateUserRequest(
                "A@x.com", "Passw0rd!", "An", null, null, List.of("staff", "CUSTOMER")));

        assertThat(resp.roles()).containsExactlyInAnyOrder("STAFF", "CUSTOMER");
        verify(accessGuard).assertCanAssign(any());
        verify(auditService).log(eq("USER_CREATE"), eq("USER"), any(), any());
    }

    @Test
    @DisplayName("create: role không tồn tại trong bảng roles → lỗi validate 1001")
    void create_roleLa_nemValidationError() {
        when(userRepository.existsByEmailAndIsDeletedFalse("a@x.com")).thenReturn(false);
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(staffRole));

        assertThatThrownBy(() -> service.create(new CreateUserRequest(
                "a@x.com", "Passw0rd!", "An", null, null, List.of("STAFF", "GHOST"))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("GHOST");
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("update: thay tập role, xóa cache quyền và ghi audit USER_ROLES_CHANGE")
    void update_doiRole_evictVaAudit() {
        User u = user(9L, customerRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(u));
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(staffRole, customerRole));

        service.update(9L, new UpdateUserRequest(null, null, "ACTIVE", List.of("STAFF", "CUSTOMER")), ACTOR);

        assertThat(u.getRoleNames()).containsExactly("CUSTOMER", "STAFF");
        verify(userDetailsService).forceLogout(9L);
        verify(auditService).log(eq("USER_ROLES_CHANGE"), eq("USER"), eq(9L), any());
    }

    @Test
    @DisplayName("update: hạ quyền ADMIN active cuối cùng bị chặn dù người thao tác là ai")
    void update_adminCuoiCung_biChan() {
        User lastAdmin = user(9L, adminRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(lastAdmin));
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(staffRole));
        when(userRepository.countActiveAdmins()).thenReturn(1L);

        assertThatThrownBy(() -> service.update(9L,
                new UpdateUserRequest(null, null, "ACTIVE", List.of("STAFF")), ACTOR))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cuối cùng");
        verify(userRepository, never()).save(any());
    }

    // ---------- khóa / mở khóa ----------

    @Test
    @DisplayName("updateStatus: khóa user thành công → xóa cache quyền, thu hồi token, ghi audit")
    void updateStatus_khoaUser_thanhCong() {
        User staff = user(9L, staffRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(staff));

        UserResponse resp = service.updateStatus(9L, "INACTIVE", ACTOR);

        assertThat(resp.status()).isEqualTo("INACTIVE");
        assertThat(staff.getIsActive()).isFalse();
        verify(userDetailsService).forceLogout(9L);
        verify(auditService).log("USER_LOCK", "USER", 9L, null);
    }

    @Test
    @DisplayName("updateStatus: mở khóa user đã bị khóa")
    void updateStatus_moKhoa_thanhCong() {
        User staff = user(9L, staffRole);
        staff.setIsActive(false);
        when(userRepository.findById(9L)).thenReturn(Optional.of(staff));

        service.updateStatus(9L, "active", ACTOR);

        assertThat(staff.getIsActive()).isTrue();
        verify(auditService).log("USER_UNLOCK", "USER", 9L, null);
    }

    @Test
    @DisplayName("updateStatus: không được tự khóa chính mình")
    void updateStatus_tuKhoa_biChan() {
        when(userRepository.findById(ACTOR)).thenReturn(Optional.of(user(ACTOR, staffRole)));

        assertThatThrownBy(() -> service.updateStatus(ACTOR, "INACTIVE", ACTOR))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("tự khóa");
    }

    @Test
    @DisplayName("updateStatus: không khóa được ADMIN đang hoạt động cuối cùng")
    void updateStatus_adminCuoiCung_biChan() {
        when(userRepository.findById(9L)).thenReturn(Optional.of(user(9L, adminRole)));
        when(userRepository.countActiveAdmins()).thenReturn(1L);

        assertThatThrownBy(() -> service.updateStatus(9L, "INACTIVE", ACTOR))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cuối cùng");
    }

    @Test
    @DisplayName("updateStatus: giá trị status lạ → lỗi validate 1001")
    void updateStatus_statusLa_nemValidation() {
        assertThatThrownBy(() -> service.updateStatus(9L, "BANNED", ACTOR))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    @DisplayName("bulkUpdateStatus: id lỗi không làm hỏng id khác; trả kết quả từng id")
    void bulkUpdateStatus_traKetQuaTungId() {
        User ok = user(9L, staffRole);
        User self = user(ACTOR, adminRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(ok));
        when(userRepository.findById(ACTOR)).thenReturn(Optional.of(self));
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        BulkResultResponse result = service.bulkUpdateStatus(List.of(9L, ACTOR, 404L, 9L), "INACTIVE", ACTOR);

        assertThat(result.total()).isEqualTo(3);
        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failedCount()).isEqualTo(2);
        assertThat(ok.getIsActive()).isFalse();
        assertThat(self.getIsActive()).isTrue();
    }

    // ---------- gán role hàng loạt ----------

    @Test
    @DisplayName("bulkAssignRoles ADD: thêm role vào role hiện có")
    void bulkAssignRoles_add_giuRoleCu() {
        User u = user(9L, customerRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(u));
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(staffRole));

        BulkResultResponse result = service.bulkAssignRoles(List.of(9L), List.of("STAFF"), null, ACTOR);

        assertThat(result.successCount()).isEqualTo(1);
        assertThat(u.getRoleNames()).containsExactly("CUSTOMER", "STAFF");
        verify(userDetailsService).forceLogout(9L);
    }

    @Test
    @DisplayName("bulkAssignRoles REPLACE: thay toàn bộ role")
    void bulkAssignRoles_replace_thayToanBo() {
        User u = user(9L, customerRole, staffRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(u));
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(staffRole));

        service.bulkAssignRoles(List.of(9L), List.of("STAFF"), "replace", ACTOR);

        assertThat(u.getRoleNames()).containsExactly("STAFF");
    }

    @Test
    @DisplayName("bulkAssignRoles REMOVE hết role → tự về CUSTOMER (đặc quyền tối thiểu)")
    void bulkAssignRoles_removeHet_veCustomer() {
        User u = user(9L, staffRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(u));
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(staffRole));

        service.bulkAssignRoles(List.of(9L), List.of("STAFF"), "REMOVE", ACTOR);

        assertThat(u.getRoleNames()).containsExactly("CUSTOMER");
    }

    @Test
    @DisplayName("bulkAssignRoles: không được tự đổi role của chính mình; id khác vẫn xử lý")
    void bulkAssignRoles_tuDoiRole_biTuChoiTrongItem() {
        User other = user(9L, customerRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(other));
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(staffRole));

        BulkResultResponse result = service.bulkAssignRoles(List.of(ACTOR, 9L), List.of("STAFF"), "ADD", ACTOR);

        assertThat(result.items()).extracting(BulkResultResponse.Item::success).containsExactly(false, true);
        assertThat(other.hasRole("STAFF")).isTrue();
    }

    @Test
    @DisplayName("bulkAssignRoles: guard từ chối leo thang đặc quyền → ném 1003, không sửa user nào")
    void bulkAssignRoles_guardTuChoi_nem1003() {
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(adminRole));
        doThrow(new AppException(ErrorCode.ACCESS_DENIED, "Chỉ ADMIN mới được gán role ADMIN"))
                .when(accessGuard).assertCanAssign(any());

        assertThatThrownBy(() -> service.bulkAssignRoles(List.of(9L), List.of("ADMIN"), "ADD", ACTOR))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("bulkAssignRoles: mode lạ → lỗi validate")
    void bulkAssignRoles_modeLa_nemValidation() {
        assertThatThrownBy(() -> service.bulkAssignRoles(List.of(9L), List.of("STAFF"), "MERGE", ACTOR))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("mode");
    }

    @Test
    @DisplayName("bulkAssignRoles: gỡ ADMIN khỏi ADMIN cuối cùng bị chặn trong item")
    void bulkAssignRoles_adminCuoiCung_itemThatBai() {
        User lastAdmin = user(9L, adminRole);
        when(userRepository.findById(9L)).thenReturn(Optional.of(lastAdmin));
        when(roleRepository.findByNameIn(anyCollection())).thenReturn(List.of(adminRole));
        when(userRepository.countActiveAdmins()).thenReturn(1L);

        BulkResultResponse result = service.bulkAssignRoles(List.of(9L), List.of("ADMIN"), "REMOVE", ACTOR);

        assertThat(result.failedCount()).isEqualTo(1);
        assertThat(lastAdmin.hasRole("ADMIN")).isTrue();
        assertThat(Set.copyOf(lastAdmin.getRoleNames())).containsExactly("ADMIN");
    }
}
