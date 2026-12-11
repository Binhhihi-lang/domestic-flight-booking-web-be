package com.example.domesticflightbookingwebbackend.security;

import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("JwtService — Sinh và đọc Slim JWT Access/Refresh Token")
class JwtServiceTest {

    private static final String SIGNER_KEY = "test-secret-key-that-is-long-enough-for-hs256-1234567890";

    private JwtService jwtService;
    private User user;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SIGNER_KEY, 3600, 1209600);
        user = buildUser();
    }

    @Test
    @DisplayName("generateAccessToken: mang đầy đủ các claim chuẩn sub, type, jti, roles, iat, exp")
    void generateAccessToken_userHopLe_mangDuClaimTheoHopDong() throws Exception {
        String token = jwtService.generateAccessToken(user);

        JWTClaimsSet claims = SignedJWT.parse(token).getJWTClaimsSet();

        assertThat(claims.getSubject()).isEqualTo("42");
        assertThat(claims.getStringClaim("type")).isEqualTo("access");
        assertThat(claims.getJWTID()).isNotBlank();
        assertThat(claims.getStringListClaim("roles")).containsExactly("ROLE_CUSTOMER");
        assertThat(claims.getIssueTime()).isNotNull();
        assertThat(claims.getExpirationTime()).isNotNull();
    }

    /** Slim JWT: quyền đọc từ Redis/DB, không nằm trong token. */
    @Test
    @DisplayName("generateAccessToken: tuân thủ Slim JWT, không nhồi permissions và email vào token")
    void generateAccessToken_slimJwt_khongChuaPermissionsVaEmail() throws Exception {
        JWTClaimsSet claims = SignedJWT.parse(jwtService.generateAccessToken(user)).getJWTClaimsSet();

        assertThat(claims.getClaims()).doesNotContainKeys("permissions", "email");
        assertThat(claims.getClaims().keySet())
                .containsExactlyInAnyOrder("sub", "iss", "iat", "exp", "jti", "type", "roles");
    }

    @Test
    @DisplayName("generateRefreshToken: không chứa permissions và email trong payload")
    void generateRefreshToken_slimJwt_khongChuaPermissionsVaEmail() throws Exception {
        JWTClaimsSet claims = SignedJWT.parse(jwtService.generateRefreshToken(user)).getJWTClaimsSet();

        assertThat(claims.getClaims()).doesNotContainKeys("permissions", "email");
    }

    /** Token gọn: header + payload + chữ ký vẫn dưới 400 ký tự dù user có nhiều quyền. */
    @Test
    @DisplayName("generateAccessToken: giữ độ dài JWT gọn dưới 400 ký tự")
    void generateAccessToken_userCoNhieuQuyen_tokenGonDuoi400KyTu() {
        assertThat(jwtService.generateAccessToken(user).length()).isLessThan(400);
    }

    @Test
    @DisplayName("generateRefreshToken: gán đúng type=refresh và thời hạn dài hơn Access Token")
    void generateRefreshToken_taoTokenMoi_coTypeRefreshVaHanDaiHonAccess() throws Exception {
        String token = jwtService.generateRefreshToken(user);

        JWTClaimsSet claims = SignedJWT.parse(token).getJWTClaimsSet();

        assertThat(claims.getStringClaim("type")).isEqualTo("refresh");
        long accessTtl = jwtService.getAccessDurationSeconds();
        long refreshTtl = jwtService.getRefreshableDurationSeconds();
        assertThat(refreshTtl).isGreaterThan(accessTtl);
    }

    @Test
    @DisplayName("remainingSeconds: thời gian sống còn lại nằm trong khoảng [0, TTL]")
    void remainingSeconds_accessTokenConHan_namTrongKhoangKhongAm() throws Exception {
        String token = jwtService.generateAccessToken(user);
        SignedJWT parsed = jwtService.parse(token);

        long remaining = jwtService.remainingSeconds(parsed);

        assertThat(remaining).isBetween(0L, 3600L);
    }

    @Test
    @DisplayName("generateRefreshTokenWithExpiry: xoay vòng refresh token nhưng giữ nguyên hạn tuyệt đối")
    void generateRefreshTokenWithExpiry_lamMoiToken_giuNguyenHanTuyetDoi() throws Exception {
        String first = jwtService.generateRefreshToken(user);
        SignedJWT firstParsed = jwtService.parse(first);
        var originalExpiry = firstParsed.getJWTClaimsSet().getExpirationTime();

        String rotated = jwtService.generateRefreshTokenWithExpiry(user, originalExpiry.toInstant());

        JWTClaimsSet rotatedClaims = SignedJWT.parse(rotated).getJWTClaimsSet();
        assertThat(rotatedClaims.getExpirationTime()).isEqualTo(originalExpiry);
    }

    @Test
    @DisplayName("generateAccessToken: mỗi lần sinh token tạo ra một jti duy nhất khác nhau")
    void generateAccessToken_goiNhieuLan_moiTokenCoJtiKhacNhau() throws Exception {
        String t1 = jwtService.generateAccessToken(user);
        String t2 = jwtService.generateAccessToken(user);

        assertThat(SignedJWT.parse(t1).getJWTClaimsSet().getJWTID())
                .isNotEqualTo(SignedJWT.parse(t2).getJWTClaimsSet().getJWTID());
    }

    private User buildUser() {
        Permission readProfile = new Permission();
        readProfile.setPermissionKey("PROFILE_READ_SELF");
        Permission createBooking = new Permission();
        createBooking.setPermissionKey("BOOKING_CREATE");

        Role role = new Role();
        role.setName("CUSTOMER");
        Set<Permission> permissions = new HashSet<>();
        permissions.add(readProfile);
        permissions.add(createBooking);
        role.setPermissions(permissions);

        User u = new User();
        u.setId(42L);
        u.setEmail("binh@example.com");
        u.getRoles().add(role);
        return u;
    }
}
