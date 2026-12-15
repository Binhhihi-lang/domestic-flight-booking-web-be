package com.example.domesticflightbookingwebbackend.controller;

import com.example.domesticflightbookingwebbackend.common.ApiResponse;
import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.BulkPermissionStatusRequest;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.BulkRoleStatusRequest;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.CreateRoleRequest;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.PermissionStatusRequest;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.RolePermissionsRequest;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.RoleStatusRequest;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.UpdateRoleRequest;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.BulkResultResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.PermissionResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RbacAuditLogResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RoleDetailResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RoleResponse;
import com.example.domesticflightbookingwebbackend.service.RbacService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Quản trị RBAC (mục 2.4 API): catalog, CRUD role, gán quyền, khóa quyền, nhật ký.
 * Hai endpoint GET catalog dùng chung quyền {@code ROLE_READ}.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class RbacController {

    private final RbacService rbacService;

    // ---------- Role ----------

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public ApiResponse<List<RoleResponse>> listRoles() {
        return ApiResponse.success(rbacService.listRoles());
    }

    @GetMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public ApiResponse<RoleDetailResponse> getRole(@PathVariable Long id) {
        return ApiResponse.success(rbacService.getRole(id));
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('ROLE_CREATE')")
    public ResponseEntity<ApiResponse<RoleDetailResponse>> createRole(@Valid @RequestBody CreateRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tạo role thành công", rbacService.createRole(request)));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLE_UPDATE')")
    public ApiResponse<RoleDetailResponse> updateRole(@PathVariable Long id,
                                                      @Valid @RequestBody UpdateRoleRequest request) {
        return ApiResponse.success("Cập nhật role thành công", rbacService.updateRole(id, request));
    }

    @DeleteMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLE_DELETE')")
    public ApiResponse<Void> deleteRole(@PathVariable Long id) {
        rbacService.deleteRole(id);
        return ApiResponse.success("Đã xóa role", null);
    }

    /** Đồng bộ toàn bộ quyền của role (thay thế tập quyền hiện có). */
    @PutMapping("/roles/{id}/permissions")
    @PreAuthorize("hasAuthority('ROLE_ASSIGN_PERMISSION')")
    public ApiResponse<RoleDetailResponse> setRolePermissions(@PathVariable Long id,
                                                              @Valid @RequestBody RolePermissionsRequest request) {
        return ApiResponse.success("Cập nhật quyền của role thành công",
                rbacService.setRolePermissions(id, request.permissionIds()));
    }

    /** Khóa / mở khóa một vai trò (không khóa role hệ thống). */
    @PatchMapping("/roles/{id}/status")
    @PreAuthorize("hasAuthority('ROLE_UPDATE')")
    public ApiResponse<RoleResponse> setRoleStatus(@PathVariable Long id,
                                                   @Valid @RequestBody RoleStatusRequest request) {
        return ApiResponse.success("Cập nhật trạng thái role thành công",
                rbacService.setRoleActive(id, request.isActive()));
    }

    /** Khóa / mở khóa nhiều vai trò cùng lúc. */
    @PatchMapping("/roles/bulk/status")
    @PreAuthorize("hasAuthority('ROLE_UPDATE')")
    public ApiResponse<BulkResultResponse> bulkSetRoleStatus(@Valid @RequestBody BulkRoleStatusRequest request) {
        return ApiResponse.success(request.isActive() ? "Đã mở khóa các vai trò đã chọn" : "Đã khóa các vai trò đã chọn",
                rbacService.bulkSetRoleActive(request.ids(), request.isActive()));
    }

    // ---------- Permission ----------

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public ApiResponse<List<PermissionResponse>> listPermissions(
            ListQuery query,
            @RequestParam(required = false) String module) {
        return ApiResponse.success(rbacService.listPermissions(query, module));
    }

    @PatchMapping("/permissions/{id}/status")
    @PreAuthorize("hasAuthority('PERMISSION_UPDATE')")
    public ApiResponse<PermissionResponse> setPermissionStatus(@PathVariable Long id,
                                                               @Valid @RequestBody PermissionStatusRequest request) {
        return ApiResponse.success("Cập nhật trạng thái quyền thành công",
                rbacService.setPermissionActive(id, request.isActive()));
    }

    @PatchMapping("/permissions/bulk/status")
    @PreAuthorize("hasAuthority('PERMISSION_UPDATE')")
    public ApiResponse<BulkResultResponse> bulkSetPermissionStatus(
            @Valid @RequestBody BulkPermissionStatusRequest request) {
        return ApiResponse.success(request.isActive() ? "Đã mở khóa các quyền đã chọn" : "Đã khóa các quyền đã chọn",
                rbacService.bulkSetPermissionActive(request.ids(), request.isActive()));
    }

    // ---------- Audit ----------

    @GetMapping("/rbac-audit-logs")
    @PreAuthorize("hasAuthority('RBAC_AUDIT_READ')")
    public ApiResponse<PageData<RbacAuditLogResponse>> listAuditLogs(
            ListQuery query,
            @RequestParam(required = false) String action,
            @RequestParam(name = "target_type", required = false) String targetType) {
        return ApiResponse.success(rbacService.listAuditLogs(query, action, targetType));
    }
}
