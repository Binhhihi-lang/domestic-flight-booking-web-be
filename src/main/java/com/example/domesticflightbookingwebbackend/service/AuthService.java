package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.request.auth.ChangePasswordRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.GoogleLoginRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.LoginRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.PasswordResetConfirmRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.PasswordResetRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.RegisterRequest;
import com.example.domesticflightbookingwebbackend.dto.response.auth.AuthenticatedUserResponse;
import com.example.domesticflightbookingwebbackend.dto.response.auth.LoginResponse;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.entity.redis.InvalidatedToken;
import com.example.domesticflightbookingwebbackend.entity.redis.PasswordResetToken;
import com.example.domesticflightbookingwebbackend.entity.redis.RefreshToken;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.mapper.UserMapper;
import com.example.domesticflightbookingwebbackend.repository.RoleRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.InvalidatedTokenRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.PasswordResetTokenRepository;
import com.example.domesticflightbookingwebbackend.repository.redis.RefreshTokenRepository;
import com.example.domesticflightbookingwebbackend.security.GoogleTokenVerifier;
import com.example.domesticflightbookingwebbackend.security.GoogleUserInfo;
import com.example.domesticflightbookingwebbackend.security.JwtService;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import com.example.domesticflightbookingwebbackend.service.mail.MailMessage;
import com.example.domesticflightbookingwebbackend.service.mail.MailService;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/** Nghiệp vụ Authentication & Account (mục 2.1 — API Design v0.2). */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /** TTL token đặt lại mật khẩu (giây) — quyết định open item #2: 15 phút. */
    private static final long PASSWORD_RESET_TTL_SECONDS = 15 * 60;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final UserDetailsServiceImpl userDetailsService;
    private final InvalidatedTokenRepository invalidatedTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final MailService mailService;
    private final GoogleTokenVerifier googleTokenVerifier;

    /** Gốc liên kết đặt lại mật khẩu — trang FE nhận token qua query string. */
    @Value("${app.auth.reset-link-base:http://localhost:4200/forgot-password}")
    private String resetLinkBase;

    // ================== REGISTER ==================

    @Transactional
    public LoginResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailAndIsDeletedFalse(email)) {
            throw new DuplicateResourceException("Email đã được sử dụng");
        }

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(() -> new BusinessException("Role CUSTOMER chưa được seed"));

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setAuthProvider("LOCAL");
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone());
        user.getRoles().add(customerRole);
        user.setIsActive(true);
        user.setIsDeleted(false);
        userRepository.save(user);

        return issueSession(user);
    }

    // ================== LOGIN ==================

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmailAndIsDeletedFalse(email).orElse(null);

        // Message 1007 KHÔNG phân biệt sai email hay sai mật khẩu (chống dò tài khoản)
        if (user == null || user.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new AppException(ErrorCode.ACCOUNT_INACTIVE);
        }

        return issueSession(user);
    }

    // ================== GOOGLE LOGIN / SIGN-UP ==================

    @Transactional
    public LoginResponse loginWithGoogle(GoogleLoginRequest request) {
        GoogleUserInfo info = googleTokenVerifier.verify(request.idToken());
        String email = normalizeEmail(info.email());

        User user = userRepository.findByGoogleIdAndIsDeletedFalse(info.sub())
                .or(() -> userRepository.findByEmailAndIsDeletedFalse(email))
                .orElse(null);

        if (user == null) {
            Role customerRole = roleRepository.findByName("CUSTOMER")
                    .orElseThrow(() -> new BusinessException("Role CUSTOMER chưa được seed"));
            user = new User();
            user.setEmail(email);
            user.setPasswordHash(null);
            user.setGoogleId(info.sub());
            user.setAuthProvider("GOOGLE");
            user.setFullName(info.fullName());
            user.setAvatarUrl(info.avatarUrl());
            user.getRoles().add(customerRole);
            user.setIsActive(true);
            user.setIsDeleted(false);
            userRepository.save(user);
        } else {
            if (!Boolean.TRUE.equals(user.getIsActive())) {
                throw new AppException(ErrorCode.ACCOUNT_INACTIVE);
            }
            boolean changed = false;
            if (user.getGoogleId() == null) {
                user.setGoogleId(info.sub());
                user.setAuthProvider(user.getPasswordHash() != null ? "BOTH" : "GOOGLE");
                changed = true;
            }
            if ((user.getAvatarUrl() == null || user.getAvatarUrl().isBlank())
                    && info.avatarUrl() != null && !info.avatarUrl().isBlank()) {
                user.setAvatarUrl(info.avatarUrl());
                changed = true;
            }
            if (changed) {
                userRepository.save(user);
            }
        }

        return issueSession(user);
    }

    private LoginResponse issueSession(User user) {
        assertHasActiveRole(user);
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);
        saveRefreshToken(user.getId(), refreshToken);

        AuthenticatedUserResponse userResponse = userMapper.toAuthenticatedResponse(
                user, userMapper.extractPermissionKeys(user));

        return new LoginResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtService.getAccessDurationSeconds(),
                userResponse
        );
    }

    // ================== LOGOUT ==================

    /**
     * Đưa access token vào blacklist (TTL = thời gian còn lại) và thu hồi
     * refresh token. Nhờ vậy token cũ bị từ chối ngay ở request kế tiếp.
     */
    public void logout(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return;
        }
        try {
            SignedJWT jwt = jwtService.parse(accessToken);
            String jwtId = jwt.getJWTClaimsSet().getJWTID();
            long remaining = jwtService.remainingSeconds(jwt);
            if (jwtId != null && remaining > 0) {
                invalidatedTokenRepository.save(InvalidatedToken.builder()
                        .id(jwtId)
                        .ttl(remaining)
                        .build());
            }
            String userId = jwt.getJWTClaimsSet().getSubject();
            if (userId != null) {
                revokeAllRefreshTokens(Long.valueOf(userId));
            }
        } catch (Exception e) {
            // Token hỏng/không parse được: logout vẫn coi như thành công (client xóa token)
            log.warn("Logout với token không hợp lệ: {}", e.getMessage());
        }
    }

    // ================== REFRESH ==================

    /**
     * Xoay vòng refresh token: xóa token cũ, cấp cặp mới, GIỮ NGUYÊN hạn tuyệt
     * đối của phiên (không kéo dài vô hạn).
     */
    @Transactional(readOnly = true)
    public LoginResponse refresh(String refreshToken) {
        SignedJWT jwt;
        try {
            jwt = jwtService.parse(refreshToken);
        } catch (Exception e) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        String jwtId;
        String userId;
        Date expiry;
        try {
            jwtId = jwt.getJWTClaimsSet().getJWTID();
            userId = jwt.getJWTClaimsSet().getSubject();
            expiry = jwt.getJWTClaimsSet().getExpirationTime();
        } catch (Exception e) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        // Refresh token phải còn trong whitelist Redis (chưa bị thu hồi)
        if (refreshTokenRepository.findById(jwtId).isEmpty()) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        if (expiry == null || expiry.before(new Date())) {
            refreshTokenRepository.deleteById(jwtId);
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        User user = userRepository.findById(Long.valueOf(userId)).orElse(null);
        if (user == null || Boolean.TRUE.equals(user.getIsDeleted())
                || !Boolean.TRUE.equals(user.getIsActive())) {
            throw new AppException(ErrorCode.ACCOUNT_INACTIVE);
        }
        assertHasActiveRole(user);

        refreshTokenRepository.deleteById(jwtId);

        Instant absoluteExpiry = expiry.toInstant();
        String newAccess = jwtService.generateAccessToken(user);
        String newRefresh = jwtService.generateRefreshTokenWithExpiry(user, absoluteExpiry);
        saveRefreshToken(user.getId(), newRefresh);

        AuthenticatedUserResponse userResponse = userMapper.toAuthenticatedResponse(
                user, userMapper.extractPermissionKeys(user));

        return new LoginResponse(newAccess, newRefresh, "Bearer",
                jwtService.getAccessDurationSeconds(), userResponse);
    }

    // ================== PASSWORD RESET ==================

    /**
     * Tạo token đặt lại mật khẩu và gửi email. Luôn trả token/message trung tính
     * dù email có tồn tại hay không (chống dò tài khoản).
     *
     * <p>Token vẫn trả về trong response để luồng test được khi chưa có mail
     * server; đặt {@code app.auth.expose-reset-token=false} ở production.
     */
    @Transactional(readOnly = true)
    public String requestPasswordReset(PasswordResetRequest request) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmailAndIsDeletedFalse(email).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            // Log để chẩn đoán "không nhận được mail" — response vẫn trung tính.
            log.info("Yêu cầu đặt lại mật khẩu cho email không tồn tại hoặc đã tắt: {}", email);
            return null;
        }
        log.info("Yêu cầu đặt lại mật khẩu hợp lệ: user id={}, email={}", user.getId(), email);

        // Thu hồi token reset cũ trước khi phát token mới
        passwordResetTokenRepository.deleteAll(
                passwordResetTokenRepository.findByUserId(String.valueOf(user.getId())));

        String token = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(PASSWORD_RESET_TTL_SECONDS);

        passwordResetTokenRepository.save(PasswordResetToken.builder()
                .id(token)
                .userId(String.valueOf(user.getId()))
                .email(user.getEmail())
                .fullName(user.getFullName())
                .requestedAt(now)
                .expiresAt(expiresAt)
                .ttl(PASSWORD_RESET_TTL_SECONDS)
                .build());

        // Gửi mail hỏng thì KHÔNG làm hỏng request: người dùng vẫn thấy thông báo
        // trung tính, và có thể yêu cầu lại.
        try {
            mailService.sendPasswordReset(new MailMessage(
                    user.getEmail(), user.getFullName(),
                    resetLinkBase + "?token=" + token, expiresAt));
        } catch (RuntimeException e) {
            log.error("Không gửi được thư đặt lại mật khẩu cho user id={} ({})",
                    user.getId(), user.getEmail(), e);
        }

        return token;
    }

    @Transactional
    public void confirmPasswordReset(PasswordResetConfirmRequest request) {
        PasswordResetToken stored = passwordResetTokenRepository.findById(request.token())
                .orElseThrow(() -> new AppException(ErrorCode.BUSINESS_RULE_VIOLATION,
                        "Token đặt lại mật khẩu không hợp lệ hoặc đã hết hạn"));

        // Redis tự xóa khi hết TTL, nhưng vẫn kiểm tra để không phụ thuộc đồng hồ Redis
        if (stored.getExpiresAt() != null && stored.getExpiresAt().isBefore(Instant.now())) {
            passwordResetTokenRepository.deleteById(request.token());
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION,
                    "Token đặt lại mật khẩu không hợp lệ hoặc đã hết hạn");
        }

        User user = userRepository.findById(Long.valueOf(stored.getUserId()))
                .orElseThrow(() -> new AppException(ErrorCode.BUSINESS_RULE_VIOLATION,
                        "Token đặt lại mật khẩu không hợp lệ hoặc đã hết hạn"));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        if (user.getGoogleId() != null) {
            user.setAuthProvider("BOTH");
        }
        userRepository.save(user);

        // Token dùng một lần
        passwordResetTokenRepository.deleteById(request.token());
        // Đổi mật khẩu → thu hồi mọi phiên đăng nhập cũ
        revokeAllRefreshTokens(user.getId());
        userDetailsService.evictAuthorities(user.getId());

        log.info("Đặt lại mật khẩu thành công cho user id={}", user.getId());
    }

    // ================== CHANGE PASSWORD ==================

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));

        if (user.getPasswordHash() == null) {
            throw new BusinessException("Tài khoản đăng nhập bằng Google chưa có mật khẩu. Vui lòng dùng chức năng Quên mật khẩu để thiết lập mật khẩu mới.");
        }

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        if (user.getGoogleId() != null) {
            user.setAuthProvider("BOTH");
        }
        userRepository.save(user);

        revokeAllRefreshTokens(user.getId());
        userDetailsService.evictAuthorities(user.getId());
    }

    // ================== Helpers ==================

    /**
     * Chặn cấp phiên khi MỌI vai trò của user đều bị khóa: nếu vẫn cấp token,
     * request kế tiếp sẽ không còn authority nào và bị 401 ngay. Chỉ cần một vai
     * trò đang hoạt động là đủ (quyền hiệu lực = hợp quyền của các vai trò đang mở).
     */
    private void assertHasActiveRole(User user) {
        boolean hasActiveRole = user.getRoles() != null && user.getRoles().stream()
                .anyMatch(role -> !Boolean.FALSE.equals(role.getIsActive()));
        if (!hasActiveRole) {
            log.warn("Chặn cấp phiên cho user id={} vì mọi vai trò đều đã bị khóa", user.getId());
            throw new AppException(ErrorCode.ACCOUNT_INACTIVE,
                    "Tài khoản không còn vai trò đang hoạt động. Vui lòng liên hệ quản trị viên.");
        }
    }

    private void saveRefreshToken(Long userId, String refreshToken) {
        try {
            SignedJWT jwt = jwtService.parse(refreshToken);
            String jwtId = jwt.getJWTClaimsSet().getJWTID();
            long ttl = jwtService.remainingSeconds(jwt);
            refreshTokenRepository.save(new RefreshToken(jwtId, String.valueOf(userId), ttl));
        } catch (Exception e) {
            throw new IllegalStateException("Không lưu được refresh token", e);
        }
    }

    private void revokeAllRefreshTokens(Long userId) {
        List<RefreshToken> tokens = refreshTokenRepository.findByUserId(String.valueOf(userId));
        refreshTokenRepository.deleteAll(tokens);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
