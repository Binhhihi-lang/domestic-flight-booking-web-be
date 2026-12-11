package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.common.PageMapper;
import com.example.domesticflightbookingwebbackend.dto.request.user.CreateUserRequest;
import com.example.domesticflightbookingwebbackend.dto.request.user.UpdateUserRequest;
import com.example.domesticflightbookingwebbackend.dto.response.rbac.BulkResultResponse;
import com.example.domesticflightbookingwebbackend.dto.response.auth.UserResponse;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.exception.ResourceNotFoundException;
import com.example.domesticflightbookingwebbackend.mapper.UserMapper;
import com.example.domesticflightbookingwebbackend.repository.RoleRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.RefreshTokenRepository;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** User Management cho ADMIN (mục 2.3 API v0.2, USR-01 → USR-05). */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    /** Role mặc định khi một user bị gỡ hết role (đặc quyền tối thiểu). */
    private static final String DEFAULT_ROLE = "CUSTOMER";
    /** Whitelist sort theo tên field HỢP ĐỒNG API (snake_case). */
    private static final String[] SORT_WHITELIST = {"email", "full_name", "created_at"};

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final UserDetailsServiceImpl userDetailsService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RbacAccessGuard accessGuard;
    private final RbacAuditService auditService;

    // ================== LIST / DETAIL ==================

    @Transactional(readOnly = true)
    public PageData<UserResponse> list(ListQuery query, String status, String role) {
        Pageable pageable = PageMapper.toPageable(query, "createdAt", SORT_WHITELIST);
        Page<User> page = userRepository.findAll(buildFilter(query, status, role), pageable);
        return PageMapper.toPageData(page, userMapper::toResponse);
    }

    private Specification<User> buildFilter(ListQuery query, String status, String role) {
        return (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            // BR-LIST-04: không bao giờ lộ user đã xóa mềm
            predicates.add(cb.isFalse(root.get("isDeleted")));

            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("isActive"), "ACTIVE".equalsIgnoreCase(status)));
            }
            if (role != null && !role.isBlank()) {
                predicates.add(cb.equal(root.join("roles").get("name"), role.toUpperCase()));
            }

            String keyword = query.getKeywordOrNull();
            if (keyword != null) {
                String like = "%" + keyword.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("email")), like),
                        cb.like(cb.lower(root.get("fullName")), like),
                        cb.like(cb.lower(root.get("phone")), like)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return userMapper.toResponse(findOrThrow(id));
    }

    // ================== CREATE ==================

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailAndIsDeletedFalse(email)) {
            throw new DuplicateResourceException("Email đã được sử dụng");
        }

        Set<Role> roles = resolveRoles(request.roles(), Set.of());
        accessGuard.assertCanAssign(roles);

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone());
        user.setRoles(new HashSet<>(roles));
        user.setIsActive(!"INACTIVE".equalsIgnoreCase(request.status()));
        user.setIsDeleted(false);
        userRepository.save(user);

        auditService.log("USER_CREATE", RbacAuditService.TARGET_USER, user.getId(),
                "email=" + email + "; roles=" + roleNames(roles));

        return userMapper.toResponse(user);
    }

    // ================== UPDATE ==================

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, Long currentAdminId) {
        User user = findOrThrow(id);
        Set<Role> newRoles = resolveRoles(request.roles(), user.getRoles());
        boolean newActive = !"INACTIVE".equalsIgnoreCase(request.status());

        assertNotLastActiveAdmin(user, newRoles, newActive);
        Set<Role> changedRoles = symmetricDifference(user.getRoles(), newRoles);
        accessGuard.assertCanAssign(changedRoles);
        boolean statusChanged = Boolean.TRUE.equals(user.getIsActive()) != newActive;

        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.phone() != null) {
            user.setPhone(request.phone().isBlank() ? null : request.phone().trim());
        }
        user.setRoles(new HashSet<>(newRoles));
        user.setIsActive(newActive);
        userRepository.save(user);

        // Đổi role hoặc khóa tài khoản → buộc đăng xuất ở lần request kế tiếp
        if (!newActive) {
            userDetailsService.forceLogout(id);
            revokeAllRefreshTokens(id);
        } else if (!changedRoles.isEmpty()) {
            if (id.equals(currentAdminId)) {
                userDetailsService.evictAuthorities(id);
            } else {
                userDetailsService.forceLogout(id);
            }
        } else {
            userDetailsService.evictAuthorities(id);
        }
        if (!changedRoles.isEmpty()) {
            auditService.log("USER_ROLES_CHANGE", RbacAuditService.TARGET_USER, id,
                    "roles=" + roleNames(newRoles));
        }
        if (statusChanged) {
            auditService.log(newActive ? "USER_UNLOCK" : "USER_LOCK", RbacAuditService.TARGET_USER, id, null);
        }

        return userMapper.toResponse(user);
    }

    // ================== DELETE (soft) ==================

    @Transactional
    public void delete(Long id) {
        User user = findOrThrow(id);

        // USR-05 + ràng buộc 14/10: ADMIN không xóa ADMIN (chỉ hạ quyền nếu còn ADMIN khác)
        if (user.hasRole("ADMIN")) {
            log.warn("Từ chối xóa tài khoản ADMIN id={}", id);
            throw new BusinessException("Không thể xóa tài khoản ADMIN");
        }

        // USR-05: soft delete — đặt is_active=false + is_deleted=true, giữ lịch sử
        user.setIsActive(false);
        user.setIsDeleted(true);
        user.setDeletedAt(LocalDateTime.now());
        userRepository.save(user);

        userDetailsService.forceLogout(id);
        revokeAllRefreshTokens(id);
    }

    // ================== KHÓA / MỞ KHÓA (đơn lẻ + hàng loạt) ==================

    /** PATCH /users/{id}/status — khóa hoặc mở khóa một tài khoản. */
    @Transactional
    public UserResponse updateStatus(Long id, String status, Long actorId) {
        boolean active = parseStatus(status);
        User user = findOrThrow(id);
        applyStatus(user, active, actorId);
        return userMapper.toResponse(user);
    }

    /** PATCH /users/bulk/status — mỗi id xử lý độc lập; kiểm tra luôn chạy trước khi sửa. */
    @Transactional
    public BulkResultResponse bulkUpdateStatus(List<Long> ids, String status, Long actorId) {
        boolean active = parseStatus(status);
        List<BulkResultResponse.Item> items = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(ids)) {
            try {
                applyStatus(findOrThrow(id), active, actorId);
                items.add(new BulkResultResponse.Item(id, true, active ? "Đã mở khóa" : "Đã khóa"));
            } catch (AppException ex) {
                items.add(new BulkResultResponse.Item(id, false, ex.getMessage()));
            }
        }
        return BulkResultResponse.of(items);
    }

    private void applyStatus(User user, boolean active, Long actorId) {
        if (!active && user.getId().equals(actorId)) {
            throw new BusinessException("Không thể tự khóa tài khoản của chính mình");
        }
        if (Boolean.valueOf(active).equals(user.getIsActive())) {
            return;
        }
        assertNotLastActiveAdmin(user, user.getRoles(), active);

        user.setIsActive(active);
        userRepository.save(user);

        if (!active) {
            userDetailsService.forceLogout(user.getId());
            revokeAllRefreshTokens(user.getId());
        } else {
            userDetailsService.evictAuthorities(user.getId());
        }
        auditService.log(active ? "USER_UNLOCK" : "USER_LOCK", RbacAuditService.TARGET_USER, user.getId(), null);
    }

    // ================== GÁN ROLE HÀNG LOẠT ==================

    /** PATCH /users/bulk/roles — mode ADD | REMOVE | REPLACE (mặc định ADD). */
    @Transactional
    public BulkResultResponse bulkAssignRoles(List<Long> ids, List<String> roleNames, String mode, Long actorId) {
        String effectiveMode = mode == null || mode.isBlank() ? "ADD" : mode.trim().toUpperCase();
        if (!List.of("ADD", "REMOVE", "REPLACE").contains(effectiveMode)) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "mode chỉ nhận ADD, REMOVE hoặc REPLACE");
        }
        Set<Role> requested = resolveRoles(roleNames, "REMOVE".equals(effectiveMode) ? null : Set.of());
        accessGuard.assertCanAssign(requested);

        List<BulkResultResponse.Item> items = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(ids)) {
            try {
                if (id.equals(actorId)) {
                    throw new BusinessException("Không thể tự đổi role của chính mình");
                }
                applyRoles(findOrThrow(id), requested, effectiveMode);
                items.add(new BulkResultResponse.Item(id, true, "Đã cập nhật role (" + effectiveMode + ")"));
            } catch (AppException ex) {
                items.add(new BulkResultResponse.Item(id, false, ex.getMessage()));
            }
        }
        return BulkResultResponse.of(items);
    }

    private void applyRoles(User user, Set<Role> requested, String mode) {
        Set<Role> target = new HashSet<>(user.getRoles());
        switch (mode) {
            case "REMOVE" -> target.removeAll(requested);
            case "REPLACE" -> {
                target.clear();
                target.addAll(requested);
            }
            default -> target.addAll(requested);
        }
        if (target.isEmpty()) {
            target.add(roleRepository.findByName(DEFAULT_ROLE)
                    .orElseThrow(() -> new BusinessException("Role chưa được seed: " + DEFAULT_ROLE)));
        }
        if (symmetricDifference(user.getRoles(), target).isEmpty()) {
            return;
        }
        assertNotLastActiveAdmin(user, target, Boolean.TRUE.equals(user.getIsActive()));

        user.setRoles(target);
        userRepository.save(user);
        userDetailsService.forceLogout(user.getId());
        auditService.log("USER_ROLES_CHANGE", RbacAuditService.TARGET_USER, user.getId(),
                "mode=" + mode + "; roles=" + roleNames(target));
    }

    // ================== RESET PASSWORD (ADMIN) ==================

    /**
     * Đặt lại mật khẩu thành mật khẩu tạm ngẫu nhiên và trả về cho ADMIN
     * (open item #4 — không có mail server).
     */
    @Transactional
    public String resetPassword(Long id) {
        User user = findOrThrow(id);
        String temporaryPassword = generateTemporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        userRepository.save(user);

        revokeAllRefreshTokens(id);
        userDetailsService.evictAuthorities(id);
        return temporaryPassword;
    }

    // ================== Helpers ==================

    private User findOrThrow(Long id) {
        return userRepository.findById(id)
                .filter(u -> !Boolean.TRUE.equals(u.getIsDeleted()))
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));
    }

    /**
     * Tra role theo tên trong bảng roles (hỗ trợ role tùy biến); tên lạ → 1001.
     * Nếu {@code alreadyHeld != null}, chặn gán mới role đang bị khóa ({@code isActive = false}).
     */
    private Set<Role> resolveRoles(List<String> roles, Collection<Role> alreadyHeld) {
        if (roles == null || roles.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Phải chọn ít nhất một role");
        }
        Set<String> names = roles.stream()
                .filter(n -> n != null && !n.isBlank())
                .map(n -> n.trim().toUpperCase())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (names.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Phải chọn ít nhất một role");
        }
        List<Role> found = roleRepository.findByNameIn(names);
        Set<String> foundNames = found.stream().map(Role::getName).collect(Collectors.toSet());
        List<String> unknown = names.stream().filter(n -> !foundNames.contains(n)).toList();
        if (!unknown.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Role không tồn tại: " + String.join(", ", unknown));
        }
        if (alreadyHeld != null) {
            for (Role r : found) {
                if (!Boolean.TRUE.equals(r.getIsActive()) && !alreadyHeld.contains(r)) {
                    throw new BusinessException("Role đang bị khóa, không thể gán mới: " + r.getName());
                }
            }
        }
        return new LinkedHashSet<>(found);
    }

    private boolean parseStatus(String status) {
        if ("ACTIVE".equalsIgnoreCase(status)) {
            return true;
        }
        if ("INACTIVE".equalsIgnoreCase(status)) {
            return false;
        }
        throw new AppException(ErrorCode.VALIDATION_ERROR, "status chỉ nhận ACTIVE hoặc INACTIVE");
    }

    /**
     * Chặn khóa / hạ quyền / gỡ role ADMIN của ADMIN đang hoạt động CUỐI CÙNG (bất kể ai thao tác),
     * tránh hệ thống không còn ai quản trị.
     */
    private void assertNotLastActiveAdmin(User user, Collection<Role> newRoles, boolean newActive) {
        boolean isActiveAdmin = user.hasRole("ADMIN") && Boolean.TRUE.equals(user.getIsActive());
        boolean stillActiveAdmin = newActive && newRoles.stream().anyMatch(r -> "ADMIN".equals(r.getName()));
        if (isActiveAdmin && !stillActiveAdmin && userRepository.countActiveAdmins() <= 1) {
            throw new BusinessException(
                    "Không thể thực hiện: đây là tài khoản ADMIN đang hoạt động cuối cùng");
        }
    }

    private Set<Role> symmetricDifference(Collection<Role> a, Collection<Role> b) {
        Set<Role> diff = new HashSet<>(a);
        diff.addAll(b);
        Set<Role> common = new HashSet<>(a);
        common.retainAll(b);
        diff.removeAll(common);
        return diff;
    }

    private List<String> roleNames(Collection<Role> roles) {
        return roles.stream().map(Role::getName).sorted().toList();
    }

    private void revokeAllRefreshTokens(Long userId) {
        refreshTokenRepository.deleteAll(refreshTokenRepository.findByUserId(String.valueOf(userId)));
    }

    private String generateTemporaryPassword() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}
