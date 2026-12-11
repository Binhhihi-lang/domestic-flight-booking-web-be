package com.example.domesticflightbookingwebbackend.entity;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "google_id", length = 255)
    private String googleId;

    @Column(name = "auth_provider", nullable = false, length = 20)
    private String authProvider = "LOCAL";

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "avatar_url", columnDefinition = "TEXT")
    private String avatarUrl;

    /** Một user có nhiều role (V32: bảng nối user_roles); quyền hiệu lực = hợp quyền của các role. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "is_deleted", nullable = false)
    private Boolean isDeleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public boolean hasRole(String roleName) {
        return roles != null && roles.stream().anyMatch(r -> r.getName().equals(roleName));
    }

    /** Tên các role, sắp xếp ổn định theo bảng chữ cái. */
    public List<String> getRoleNames() {
        if (roles == null) {
            return List.of();
        }
        return roles.stream().map(Role::getName).sorted().toList();
    }

    /**
     * Role đại diện dùng cho nhãn hiển thị / chat: ADMIN &gt; STAFF &gt; role tùy biến
     * (theo alphabet) &gt; CUSTOMER. Không dùng để kiểm tra quyền.
     */
    public String getPrimaryRoleName() {
        List<String> names = getRoleNames();
        if (names.isEmpty()) {
            return null;
        }
        for (String preferred : List.of("ADMIN", "STAFF")) {
            if (names.contains(preferred)) {
                return preferred;
            }
        }
        return names.stream().filter(n -> !"CUSTOMER".equals(n)).findFirst().orElse("CUSTOMER");
    }
}
