package com.example.domesticflightbookingwebbackend.security;

import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Xác thực Google ID Token (RS256) qua Google JWKS bằng {@link NimbusJwtDecoder}
 * có sẵn trong {@code spring-boot-starter-security-oauth2-resource-server}.
 */
@Component
public class NimbusGoogleTokenVerifier implements GoogleTokenVerifier {

    private static final String GOOGLE_JWKS_URI = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> VALID_ISSUERS = Set.of(
            "https://accounts.google.com",
            "accounts.google.com"
    );
    private static final String PLACEHOLDER_PREFIX = "YOUR_GOOGLE_CLIENT_ID";

    private final String clientId;
    private volatile JwtDecoder jwtDecoder;

    public NimbusGoogleTokenVerifier(@Value("${app.auth.google.client-id:}") String clientId) {
        this.clientId = clientId == null ? "" : clientId.trim();
    }

    @Override
    public GoogleUserInfo verify(String idToken) {
        if (clientId.isBlank() || clientId.startsWith(PLACEHOLDER_PREFIX)) {
            throw new BusinessException("Đăng nhập Google chưa được cấu hình (thiếu GOOGLE_CLIENT_ID)");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new AppException(ErrorCode.UNAUTHENTICATED, "Google ID token không hợp lệ");
        }

        Jwt jwt;
        try {
            jwt = getDecoder().decode(idToken);
        } catch (JwtException ex) {
            throw new AppException(ErrorCode.UNAUTHENTICATED, "Google ID token không hợp lệ hoặc đã hết hạn");
        }

        String issuer = jwt.getIssuer() != null ? jwt.getIssuer().toString() : jwt.getClaimAsString("iss");
        if (issuer == null || !VALID_ISSUERS.contains(issuer)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED, "Nguồn phát hành Google token không hợp lệ");
        }

        List<String> audiences = jwt.getAudience();
        if (audiences == null || !audiences.contains(clientId)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED, "Google token không thuộc ứng dụng này");
        }

        Boolean emailVerified = jwt.getClaimAsBoolean("email_verified");
        String email = jwt.getClaimAsString("email");
        String sub = jwt.getSubject();
        if (!Boolean.TRUE.equals(emailVerified) || email == null || email.isBlank() || sub == null || sub.isBlank()) {
            throw new AppException(ErrorCode.UNAUTHENTICATED, "Tài khoản Google chưa xác minh địa chỉ email");
        }

        String fullName = jwt.getClaimAsString("name");
        if (fullName == null || fullName.isBlank()) {
            fullName = email.substring(0, email.indexOf('@'));
        }
        String avatarUrl = jwt.getClaimAsString("picture");

        return new GoogleUserInfo(sub, email, true, fullName.trim(), avatarUrl);
    }

    private JwtDecoder getDecoder() {
        JwtDecoder decoder = this.jwtDecoder;
        if (decoder == null) {
            synchronized (this) {
                decoder = this.jwtDecoder;
                if (decoder == null) {
                    decoder = NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWKS_URI).build();
                    this.jwtDecoder = decoder;
                }
            }
        }
        return decoder;
    }
}
