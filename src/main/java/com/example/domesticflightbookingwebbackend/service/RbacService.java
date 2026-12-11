package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.common.PageMapper;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.CreateRoleRequest;
import com.example.domesticflightbookingwebbackend.dto.request.rbac.UpdateRoleRequest;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.BulkResultResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.PermissionResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RbacAuditLogResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RoleDetailResponse;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.RoleResponse;
import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.RbacAuditLog;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.exception.ResourceNotFoundException;
import com.example.domesticflightbookingwebbackend.repository.PermissionRepository;
import com.example.domesticflightbookingwebbackend.repository.RbacAuditLogRepository;
import com.example.domesticflightbookingwebbackend.repository.RoleRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.security.SecurityUtils;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Quản trị RBAC (mục 2.4 API): catalog role/permission, CRUD role, gán quyền cho role,
 * khóa/mở khóa permission và nhật ký thay đổi. Chi tiết quy tắc: docs/RBAC_QUAN_TRI.md.
 */
@Service
@RequiredArgsConstructor
public class RbacService {

    private static final String[] AUDIT_SORT_WHITELIST = {"created_at"};
    private static final String ADMIN_ROLE = "ADMIN";

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final UserDetailsServiceImpl userDetailsService;
    private final RbacAccessGuard accessGuard;
    private final RbacAuditService auditService;
    private final RbacAuditLogRepository auditLogRepository;

    // ================== READ ==================

    /** GET /roles — trả MẢNG TRẦN, không phân trang (BR-LIST-05). */
    @Transactional(readOnly = true)
    public List<RoleResponse> listRoles() {
        return roleRepository.findAll(Sort.by("id")).stream()
                .map(r -> new RoleResponse(r.getId(), r.getName(), r.getDescription(), r.getIsSystem(), r.getIsActive()))
                .toList();
    }

    @Transactional(readOnly = true)
    public RoleDetailResponse getRole(Long id) {
        Role role = findRoleWithPermissions(id);
        return toDetail(role);
    }

    /**
     * GET /permissions — hỗ trợ keyword (permission_key/description), filter
     * module, sort (mặc định permission_key,asc). Trả mảng trần theo BR-LIST-05.
     */
    @Transactional(readOnly = true)
    public List<PermissionResponse> listPermissions(ListQuery query, String module) {
        String keyword = query.getKeywordOrNull();
        Sort sort = resolveSort(query);

        return permissionRepository.findAll(sort).stream()
                .filter(p -> module == null || module.isBlank()
                        || module.equalsIgnoreCase(p.getModule()))
                .filter(p -> keyword == null
                        || p.getPermissionKey().toLowerCase().contains(keyword.toLowerCase())
                        || (p.getDescription() != null
                            && p.getDescription().toLowerCase().contains(keyword.toLowerCase())))
                .map(this::toPermissionResponse)
                .toList();
    }

    /** Sort chỉ nhận permission_key (mặc định asc); field khác → dùng mặc định. */
    private Sort resolveSort(ListQuery query) {
        if (!query.isSortAllowed("permission_key")) {
            return Sort.by(Sort.Direction.ASC, "permissionKey");
        }
        Sort.Direction direction = "desc".equals(query.getSortDirection())
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        return Sort.by(direction, "permissionKey");
    }

    // ================== ROLE CRUD ==================

    @Transactional
    public RoleDetailResponse createRole(CreateRoleRequest request) {
        String name = request.name().trim().toUpperCase();
        if (roleRepository.existsByName(name)) {
            throw new DuplicateResourceException("Role đã tồn tại: " + name);
        }

        Set<Permission> permissions = resolvePermissions(request.permissionIds(), Set.of());
        accessGuard.assertCanGrant(permissions);

        Role role = new Role();
        role.setName(name);
        role.setDescription(request.description() == null ? null : request.description().trim());
        role.setIsSystem(false);
        role.setIsActive(true);
        role.setPermissions(permissions);
        roleRepository.save(role);

        auditService.log("ROLE_CREATE", RbacAuditService.TARGET_ROLE, role.getId(),
                "name=" + name + "; permissions=" + keys(permissions));
        return toDetail(role);
    }

    @Transactional
    public RoleDetailResponse updateRole(Long id, UpdateRoleRequest request) {
        Role role = findRoleWithPermissions(id);

        String newName = request.name() == null ? role.getName() : request.name().trim().toUpperCase();
        if (!newName.equals(role.getName())) {
            if (Boolean.TRUE.equals(role.getIsSystem())) {
                throw new BusinessException("Không thể đổi tên role hệ thống: " + role.getName());
            }
            if (roleRepository.existsByName(newName)) {
                throw new DuplicateResourceException("Role đã tồn tại: " + newName);
            }
        }
        String before = role.getName() + "|" + role.getDescription();
        role.setName(newName);
        if (request.description() != null) {
            role.setDescription(request.description().isBlank() ? null : request.description().trim());
        }
        roleRepository.save(role);

        auditService.log("ROLE_UPDATE", RbacAuditService.TARGET_ROLE, role.getId(),
                "before=" + before + "; after=" + role.getName() + "|" + role.getDescription());
        return toDetail(role);
    }

    @Transactional
    public void deleteRole(Long id) {
        Role role = findRoleWithPermissions(id);
        if (Boolean.TRUE.equals(role.getIsSystem())) {
            throw new BusinessException("Không thể xóa role hệ thống: " + role.getName());
        }
        long userCount = userRepository.countByRoleId(id);
        if (userCount > 0) {
            throw new BusinessException("Role đang được gán cho " + userCount
                    + " người dùng — hãy gỡ role khỏi người dùng trước khi xóa");
        }
        // Lấy danh sách TRƯỚC khi xóa: sau khi xóa, bảng nối user_roles không còn dòng nào.
        List<Long> affectedUsers = userRepository.findIdsByRoleId(id);
        roleRepository.delete(role);
        userDetailsService.forceLogout(affectedUsers, currentActorIdOrNull());
        auditService.log("ROLE_DELETE", RbacAuditService.TARGET_ROLE, id, "name=" + role.getName());
    }

    // ================== KHÓA / MỞ KHÓA ROLE ==================

    @Transactional
    public RoleResponse setRoleActive(Long id, boolean active) {
        Role role = findRoleWithPermissions(id);
        applyRoleActive(role, active);
        return new RoleResponse(role.getId(), role.getName(), role.getDescription(), role.getIsSystem(), role.getIsActive());
    }

    @Transactional
    public BulkResultResponse bulkSetRoleActive(List<Long> ids, boolean active) {
        List<BulkResultResponse.Item> items = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(ids)) {
            try {
                Role role = findRoleWithPermissions(id);
                applyRoleActive(role, active);
                items.add(new BulkResultResponse.Item(id, true, active ? "Đã mở khóa" : "Đã khóa"));
            } catch (AppException ex) {
                items.add(new BulkResultResponse.Item(id, false, ex.getMessage()));
            }
        }
        return BulkResultResponse.of(items);
    }

    private void applyRoleActive(Role role, boolean active) {
        if (!active && Boolean.TRUE.equals(role.getIsSystem())) {
            throw new BusinessException("Không thể khóa role hệ thống: " + role.getName());
        }
        if (!accessGuard.isAdmin() && accessGuard.actorHoldsRole(role)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Không thể tự khóa role bạn đang giữ");
        }
        if (Boolean.valueOf(active).equals(role.getIsActive())) {
            return;
        }
        role.setIsActive(active);
        roleRepository.save(role);
        List<Long> affectedUsers = userRepository.findIdsByRoleId(role.getId());
        if (!active) {
            userDetailsService.forceLogout(affectedUsers, currentActorIdOrNull());
        } else {
            userDetailsService.evictAuthorities(affectedUsers);
        }
        auditService.log(active ? "ROLE_UNLOCK" : "ROLE_LOCK", RbacAuditService.TARGET_ROLE,
                role.getId(), "name=" + role.getName());
    }

    // ================== GÁN QUYỀN CHO ROLE ==================

    /** PUT /roles/{id}/permissions — đồng bộ toàn bộ tập quyền của role. */
    @Transactional
    public RoleDetailResponse setRolePermissions(Long roleId, List<Long> permissionIds) {
        Role role = findRoleWithPermissions(roleId);
        if (ADMIN_ROLE.equals(role.getName())) {
            throw new BusinessException("Không thể thay đổi quyền của role ADMIN");
        }
        if (!accessGuard.isAdmin() && accessGuard.actorHoldsRole(role)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Không thể tự sửa quyền của role bạn đang giữ");
        }

        Set<Permission> current = new HashSet<>(role.getPermissions());
        Set<Permission> target = resolvePermissions(permissionIds, current);

        Set<Permission> added = new LinkedHashSet<>(target);
        added.removeAll(current);
        Set<Permission> removed = new LinkedHashSet<>(current);
        removed.removeAll(target);

        // Cả cấp thêm lẫn thu hồi đều phải nằm trong tập quyền của người thao tác
        Set<Permission> changed = new LinkedHashSet<>(added);
        changed.addAll(removed);
        accessGuard.assertCanGrant(changed);

        if (!changed.isEmpty()) {
            role.setPermissions(new HashSet<>(target));
            roleRepository.save(role);
            // Mọi user đang giữ role phải đăng nhập lại hoặc nhận quyền mới ngay
            List<Long> affectedUsers = userRepository.findIdsByRoleId(roleId);
            if (!removed.isEmpty()) {
                userDetailsService.forceLogout(affectedUsers, currentActorIdOrNull());
            } else {
                userDetailsService.evictAuthorities(affectedUsers);
            }
            auditService.log("ROLE_PERMISSIONS_CHANGE", RbacAuditService.TARGET_ROLE, roleId,
                    "role=" + role.getName() + "; added=" + keys(added) + "; removed=" + keys(removed));
        }
        return toDetail(role);
    }

    // ================== KHÓA / MỞ KHÓA PERMISSION ==================

    @Transactional
    public PermissionResponse setPermissionActive(Long id, boolean active) {
        Permission permission = permissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quyền không tồn tại"));
        applyPermissionActive(permission, active);
        return toPermissionResponse(permission);
    }

    /** PATCH hàng loạt: mỗi id xử lý độc lập, mọi kiểm tra chạy TRƯỚC khi sửa nên lỗi không để lại dữ liệu dở dang. */
    @Transactional
    public BulkResultResponse bulkSetPermissionActive(List<Long> ids, boolean active) {
        List<BulkResultResponse.Item> items = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(ids)) {
            try {
                Permission permission = permissionRepository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Quyền không tồn tại"));
                applyPermissionActive(permission, active);
                items.add(new BulkResultResponse.Item(id, true, active ? "Đã mở khóa" : "Đã khóa"));
            } catch (AppException ex) {
                items.add(new BulkResultResponse.Item(id, false, ex.getMessage()));
            }
        }
        return BulkResultResponse.of(items);
    }

    private void applyPermissionActive(Permission permission, boolean active) {
        if (!active && Boolean.TRUE.equals(permission.getIsSystem())) {
            throw new BusinessException("Không thể khóa quyền hệ thống: " + permission.getPermissionKey());
        }
        if (Boolean.valueOf(active).equals(permission.getIsActive())) {
            return;
        }
        permission.setIsActive(active);
        permissionRepository.save(permission);
        List<Long> affectedUsers = userRepository.findIdsByPermissionIds(List.of(permission.getId()));
        if (!active) {
            userDetailsService.forceLogout(affectedUsers, currentActorIdOrNull());
        } else {
            userDetailsService.evictAuthorities(affectedUsers);
        }
        auditService.log(active ? "PERMISSION_UNLOCK" : "PERMISSION_LOCK",
                RbacAuditService.TARGET_PERMISSION, permission.getId(), "key=" + permission.getPermissionKey());
    }

    // ================== NHẬT KÝ ==================

    @Transactional(readOnly = true)
    public PageData<RbacAuditLogResponse> listAuditLogs(ListQuery query, String action, String targetType) {
        Pageable pageable = PageMapper.toPageable(query, "createdAt", Sort.Direction.DESC, AUDIT_SORT_WHITELIST);
        Specification<RbacAuditLog> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(root.get("action"), action.toUpperCase()));
            }
            if (targetType != null && !targetType.isBlank()) {
                predicates.add(cb.equal(root.get("targetType"), targetType.toUpperCase()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<RbacAuditLog> page = auditLogRepository.findAll(spec, pageable);
        return PageMapper.toPageData(page, l -> new RbacAuditLogResponse(l.getId(), l.getActorId(),
                l.getActorEmail(), l.getAction(), l.getTargetType(), l.getTargetId(), l.getDetail(),
                l.getCreatedAt()));
    }

    // ================== Helpers ==================

    private Role findRoleWithPermissions(Long id) {
        return roleRepository.findWithPermissionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role không tồn tại"));
    }

    /**
     * Tra permission theo id; id lạ → 404-style lỗi validate. Quyền đang khóa chỉ được giữ nếu
     * role đã có sẵn (alreadyHeld), không được cấp mới.
     */
    private Set<Permission> resolvePermissions(Collection<Long> ids, Collection<Permission> alreadyHeld) {
        if (ids == null || ids.isEmpty()) {
            return new LinkedHashSet<>();
        }
        Set<Long> distinct = new LinkedHashSet<>(ids);
        Map<Long, Permission> found = permissionRepository.findAllById(distinct).stream()
                .collect(Collectors.toMap(Permission::getId, Function.identity()));
        List<Long> unknown = distinct.stream().filter(i -> !found.containsKey(i)).toList();
        if (!unknown.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Permission không tồn tại: " + unknown);
        }
        Set<Permission> result = new LinkedHashSet<>();
        for (Long id : distinct) {
            Permission p = found.get(id);
            if (!Boolean.TRUE.equals(p.getIsActive()) && !alreadyHeld.contains(p)) {
                throw new BusinessException("Quyền đang bị khóa, không thể gán mới: " + p.getPermissionKey());
            }
            result.add(p);
        }
        return result;
    }

    private RoleDetailResponse toDetail(Role role) {
        List<PermissionResponse> permissions = role.getPermissions().stream()
                .sorted((a, b) -> a.getPermissionKey().compareTo(b.getPermissionKey()))
                .map(this::toPermissionResponse)
                .toList();
        long userCount = role.getId() == null ? 0 : userRepository.countByRoleId(role.getId());
        return new RoleDetailResponse(role.getId(), role.getName(), role.getDescription(),
                role.getIsSystem(), role.getIsActive(), userCount, permissions);
    }

    private Long currentActorIdOrNull() {
        return SecurityUtils.currentJwt()
                .map(jwt -> {
                    try {
                        return Long.valueOf(jwt.getSubject());
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                })
                .orElse(null);
    }

    private PermissionResponse toPermissionResponse(Permission p) {
        return new PermissionResponse(p.getId(), p.getPermissionKey(), p.getDescription(),
                p.getModule(), p.getIsActive(), p.getIsSystem());
    }

    private String keys(Collection<Permission> permissions) {
        return permissions.stream().map(Permission::getPermissionKey).sorted().toList().toString();
    }
}
