package com.example.domesticflightbookingwebbackend.security;

import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.entity.redis.CachedAuthorities;
import com.example.domesticflightbookingwebbackend.entity.redis.RevokedUserSession;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.CachedAuthoritiesRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.RefreshTokenRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.RevokedUserSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Nguồn authorities cho một user: đọc cache Redis trước, cache miss thì tính
 * từ DB rồi lưu lại (TTL ngắn).
 *
 * <p>Nếu user đã bị KHÓA hoặc XÓA MỀM → ném {@link BadCredentialsException} để
 * tầng filter trả 401 (1002), buộc FE đưa về trang đăng nhập ngay ở request kế tiếp.
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl {

    /** TTL của cache authorities (giây) — lưới an toàn phòng khi quên evict. */
    private static final long CACHE_TTL_SECONDS = 300L;

    private final UserRepository userRepository;
    private final CachedAuthoritiesRepository cachedAuthoritiesRepository;
    private final RevokedUserSessionRepository revokedUserSessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${jwt.access-duration:3600}")
    private long accessDurationSeconds = 3600L;

    @Transactional(readOnly = true)
    public List<GrantedAuthority> getAuthorities(Long userId) {
        String cacheKey = String.valueOf(userId);

        CachedAuthorities cached = cachedAuthoritiesRepository.findById(cacheKey).orElse(null);
        if (cached != null) {
            return cached.getAuthorities().stream()
                    .map(SimpleGrantedAuthority::new)
                    .map(GrantedAuthority.class::cast)
                    .toList();
        }

        User user = userRepository.findById(userId).orElse(null);
        if (user == null || Boolean.TRUE.equals(user.getIsDeleted()) || !Boolean.TRUE.equals(user.getIsActive())) {
            throw new BadCredentialsException("Tài khoản đã bị khóa hoặc không tồn tại");
        }

        Set<String> names = new LinkedHashSet<>();
        if (user.getRoles() != null) {
            for (Role role : user.getRoles()) {
                // Role đang bị khóa không cấp quyền cho bất kỳ ai
                if (!Boolean.TRUE.equals(role.getIsActive())) {
                    continue;
                }
                names.add("ROLE_" + role.getName());
                if (role.getPermissions() != null) {
                    for (Permission permission : role.getPermissions()) {
                        // Quyền đang bị khóa không được cấp cho bất kỳ ai (hợp quyền của các role)
                        if (Boolean.TRUE.equals(permission.getIsActive())) {
                            names.add(permission.getPermissionKey());
                        }
                    }
                }
            }
        }
        List<String> authorityNames = List.copyOf(names);

        cachedAuthoritiesRepository.save(CachedAuthorities.builder()
                .userId(cacheKey)
                .authorities(authorityNames)
                .ttl(CACHE_TTL_SECONDS)
                .build());

        return authorityNames.stream()
                .map(SimpleGrantedAuthority::new)
                .map(GrantedAuthority.class::cast)
                .toList();
    }

    /** Xóa cache quyền của một user — gọi khi đổi role, khóa, hoặc xóa user. */
    public void evictAuthorities(Long userId) {
        cachedAuthoritiesRepository.deleteById(String.valueOf(userId));
    }

    /** Xóa cache quyền của nhiều user — gọi khi đổi quyền của một role hoặc khóa một permission. */
    public void evictAuthorities(Collection<Long> userIds) {
        for (Long id : userIds) {
            evictAuthorities(id);
        }
    }

    /**
     * Buộc đăng xuất phiên hiện tại của một user ở lần request tiếp theo:
     * xóa cache quyền + đánh dấu mốc thu hồi access token trên Redis + xóa toàn bộ refresh token.
     */
    public void forceLogout(Long userId) {
        if (userId == null) {
            return;
        }
        String key = String.valueOf(userId);
        cachedAuthoritiesRepository.deleteById(key);
        revokedUserSessionRepository.save(RevokedUserSession.builder()
                .userId(key)
                .revokedAtEpochSec(Instant.now().getEpochSecond())
                .ttl(accessDurationSeconds + 60L)
                .build());
        refreshTokenRepository.deleteAll(refreshTokenRepository.findByUserId(key));
    }

    /** Buộc đăng xuất nhiều user, tùy chọn bỏ qua chính người thao tác (chỉ evict cache cho họ). */
    public void forceLogout(Collection<Long> userIds, Long excludeUserId) {
        for (Long id : userIds) {
            if (excludeUserId != null && excludeUserId.equals(id)) {
                evictAuthorities(id);
            } else {
                forceLogout(id);
            }
        }
    }
}
