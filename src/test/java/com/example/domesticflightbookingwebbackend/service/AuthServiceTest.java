package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.request.auth.ChangePasswordRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.GoogleLoginRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.LoginRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.RegisterRequest;
import com.example.domesticflightbookingwebbackend.dto.response.auth.LoginResponse;
import com.example.domesticflightbookingwebbackend.entity.Permission;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.entity.redis.RefreshToken;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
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
import com.example.domesticflightbookingwebbackend.service.mail.MailService;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("AuthService — Đăng ký, đăng nhập, Google OAuth và xoay vòng Refresh Token")
class AuthServiceTest {

    private static final String SIGNER_KEY = "test-secret-key-that-is-long-enough-for-hs256-1234567890";

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private UserMapper userMapper;
    private UserDetailsServiceImpl userDetailsService;
    private InvalidatedTokenRepository invalidatedTokenRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private PasswordResetTokenRepository passwordResetTokenRepository;
    private MailService mailService;
    private GoogleTokenVerifier googleTokenVerifier;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = new JwtService(SIGNER_KEY, 3600, 1209600);
        userMapper = new UserMapper();
        userDetailsService = mock(UserDetailsServiceImpl.class);
        invalidatedTokenRepository = mock(InvalidatedTokenRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        passwordResetTokenRepository = mock(PasswordResetTokenRepository.class);
        mailService = mock(MailService.class);
        googleTokenVerifier = mock(GoogleTokenVerifier.class);

        authService = new AuthService(
                userRepository,
                roleRepository,
                passwordEncoder,
                jwtService,
                userMapper,
                userDetailsService,
                invalidatedTokenRepository,
                refreshTokenRepository,
                passwordResetTokenRepository,
                mailService,
                googleTokenVerifier);
    }

    @Test
    @DisplayName("refresh: xoay vòng Refresh Token hợp lệ và giữ nguyên hạn tuyệt đối ban đầu")
    void refresh_tokenHopLe_xoayVongVaGiuNguyenHanTuyetDoi() throws Exception {
        User user = activeCustomer(42L);
        Instant fixedExpiry = Instant.now().plusSeconds(86400);
        String oldRefreshToken = jwtService.generateRefreshTokenWithExpiry(user, fixedExpiry);
        String oldJti = SignedJWT.parse(oldRefreshToken).getJWTClaimsSet().getJWTID();

        when(refreshTokenRepository.findById(oldJti))
                .thenReturn(Optional.of(new RefreshToken(oldJti, "42", 86400L)));
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        LoginResponse res = authService.refresh(oldRefreshToken);

        assertThat(res.accessToken()).isNotBlank();
        assertThat(res.refreshToken()).isNotBlank().isNotEqualTo(oldRefreshToken);
        assertThat(res.tokenType()).isEqualTo("Bearer");
        assertThat(res.user().id()).isEqualTo(42L);

        verify(refreshTokenRepository).deleteById(oldJti);
        ArgumentCaptor<RefreshToken> savedCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(savedCaptor.capture());
        String newJti = SignedJWT.parse(res.refreshToken()).getJWTClaimsSet().getJWTID();
        assertThat(savedCaptor.getValue().getId()).isEqualTo(newJti);
        assertThat(savedCaptor.getValue().getId()).isNotEqualTo(oldJti);

        Instant newExpiry = SignedJWT.parse(res.refreshToken()).getJWTClaimsSet().getExpirationTime().toInstant();
        assertThat(newExpiry.getEpochSecond()).isEqualTo(fixedExpiry.getEpochSecond());
    }

    @Test
    @DisplayName("refresh: từ chối khi Refresh Token không còn trong whitelist Redis")
    void refresh_khongConTrongRedis_nemUnauthenticated() {
        User user = activeCustomer(42L);
        String refreshToken = jwtService.generateRefreshToken(user);

        when(refreshTokenRepository.findById(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(refreshToken))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
    }

    @Test
    @DisplayName("refresh: từ chối khi Refresh Token đã hết hạn")
    void refresh_tokenHetHan_nemUnauthenticated() {
        User user = activeCustomer(42L);
        Instant expiredAt = Instant.now().minusSeconds(60);
        String expiredRefresh = jwtService.generateRefreshTokenWithExpiry(user, expiredAt);

        assertThatThrownBy(() -> authService.refresh(expiredRefresh))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
    }

    @Test
    @DisplayName("refresh: chặn làm mới token khi tài khoản đã bị vô hiệu hóa")
    void refresh_taiKhoanBiKhoa_nemAccountInactive() throws Exception {
        User user = activeCustomer(42L);
        user.setIsActive(false);
        String refreshToken = jwtService.generateRefreshToken(user);
        String jti = SignedJWT.parse(refreshToken).getJWTClaimsSet().getJWTID();

        when(refreshTokenRepository.findById(jti))
                .thenReturn(Optional.of(new RefreshToken(jti, "42", 3600L)));
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.refresh(refreshToken))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_INACTIVE);
    }

    @Test
    @DisplayName("login: chặn đăng nhập khi MỌI vai trò của tài khoản đều bị khóa")
    void login_moiVaiTroBiKhoa_nemAccountInactive() {
        User user = activeCustomer(42L);
        user.setPasswordHash("hashed");
        user.getRoles().forEach(role -> role.setIsActive(false));

        when(userRepository.findByEmailAndIsDeletedFalse("khach@vinafly.vn")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("MatKhau@123", "hashed")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("khach@vinafly.vn", "MatKhau@123")))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_INACTIVE);
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("refresh: chặn làm mới token khi MỌI vai trò của tài khoản đều bị khóa")
    void refresh_moiVaiTroBiKhoa_nemAccountInactive() throws Exception {
        User user = activeCustomer(42L);
        user.getRoles().forEach(role -> role.setIsActive(false));
        String refreshToken = jwtService.generateRefreshToken(user);
        String jti = SignedJWT.parse(refreshToken).getJWTClaimsSet().getJWTID();

        when(refreshTokenRepository.findById(jti))
                .thenReturn(Optional.of(new RefreshToken(jti, "42", 3600L)));
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.refresh(refreshToken))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_INACTIVE);
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("register: tạo tài khoản CUSTOMER, trả LoginResponse và lưu Refresh Token vào Redis")
    void register_duLieuHopLe_traLoginResponseVaLuuRefreshToken() {
        Role customerRole = customerRole();
        when(userRepository.existsByEmailAndIsDeletedFalse("newuser@vinafly.vn")).thenReturn(false);
        when(roleRepository.findByName("CUSTOMER")).thenReturn(Optional.of(customerRole));
        when(passwordEncoder.encode("Secret@123")).thenReturn("hashed-pw");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(99L);
            return u;
        });
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        LoginResponse res = authService.register(new RegisterRequest(
                "NewUser@VinaFly.vn", "Secret@123", "  Nguyễn Văn Mới  ", "0901234567"));

        assertThat(res.accessToken()).isNotBlank();
        assertThat(res.refreshToken()).isNotBlank();
        assertThat(res.user().email()).isEqualTo("newuser@vinafly.vn");
        assertThat(res.user().roles()).containsExactly("CUSTOMER");
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("loginWithGoogle: tự động tạo tài khoản CUSTOMER mới nếu Google ID/email chưa tồn tại")
    void loginWithGoogle_taiKhoanMoi_taoCustomerVaCapSession() {
        Role customerRole = customerRole();
        when(googleTokenVerifier.verify("valid-id-token")).thenReturn(
                new GoogleUserInfo("g-sub-123", "GoogleUser@Gmail.com", true, "Lê Thị Google", "https://img/a.png"));
        when(userRepository.findByGoogleIdAndIsDeletedFalse("g-sub-123")).thenReturn(Optional.empty());
        when(userRepository.findByEmailAndIsDeletedFalse("googleuser@gmail.com")).thenReturn(Optional.empty());
        when(roleRepository.findByName("CUSTOMER")).thenReturn(Optional.of(customerRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(101L);
            return u;
        });
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        LoginResponse res = authService.loginWithGoogle(new GoogleLoginRequest("valid-id-token"));

        assertThat(res.accessToken()).isNotBlank();
        assertThat(res.user().id()).isEqualTo(101L);
        assertThat(res.user().email()).isEqualTo("googleuser@gmail.com");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getGoogleId()).isEqualTo("g-sub-123");
        assertThat(userCaptor.getValue().getAuthProvider()).isEqualTo("GOOGLE");
        assertThat(userCaptor.getValue().getPasswordHash()).isNull();
    }

    @Test
    @DisplayName("loginWithGoogle: tự động liên kết Google ID khi trùng email tài khoản LOCAL và chuyển provider thành BOTH")
    void loginWithGoogle_trungEmailLocal_lienKetGoogleVaChuyenProviderBoth() {
        User existing = activeCustomer(55L);
        existing.setPasswordHash("bcrypt-hash");
        existing.setAuthProvider("LOCAL");

        when(googleTokenVerifier.verify("valid-id-token")).thenReturn(
                new GoogleUserInfo("g-sub-55", "khach@vinafly.vn", true, "Nguyễn Minh Anh", "https://img/b.png"));
        when(userRepository.findByGoogleIdAndIsDeletedFalse("g-sub-55")).thenReturn(Optional.empty());
        when(userRepository.findByEmailAndIsDeletedFalse("khach@vinafly.vn")).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        LoginResponse res = authService.loginWithGoogle(new GoogleLoginRequest("valid-id-token"));

        assertThat(res.user().id()).isEqualTo(55L);
        assertThat(existing.getGoogleId()).isEqualTo("g-sub-55");
        assertThat(existing.getAuthProvider()).isEqualTo("BOTH");
        assertThat(existing.getAvatarUrl()).isEqualTo("https://img/b.png");
    }

    @Test
    @DisplayName("loginWithGoogle: chặn đăng nhập Google khi tài khoản đang bị khóa")
    void loginWithGoogle_taiKhoanBiKhoa_nemAccountInactive() {
        User locked = activeCustomer(77L);
        locked.setIsActive(false);
        locked.setGoogleId("g-sub-77");

        when(googleTokenVerifier.verify("valid-id-token")).thenReturn(
                new GoogleUserInfo("g-sub-77", "khach@vinafly.vn", true, "Khách", null));
        when(userRepository.findByGoogleIdAndIsDeletedFalse("g-sub-77")).thenReturn(Optional.of(locked));

        assertThatThrownBy(() -> authService.loginWithGoogle(new GoogleLoginRequest("valid-id-token")))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_INACTIVE);
    }

    @Test
    @DisplayName("login: tài khoản chỉ đăng nhập Google chưa có mật khẩu trả về INVALID_CREDENTIALS, không gây NullPointerException")
    void login_taiKhoanGoogleChuaCoMatKhau_nemInvalidCredentialsKhongNpe() {
        User googleOnly = activeCustomer(88L);
        googleOnly.setPasswordHash(null);
        googleOnly.setAuthProvider("GOOGLE");

        when(userRepository.findByEmailAndIsDeletedFalse("khach@vinafly.vn")).thenReturn(Optional.of(googleOnly));

        assertThatThrownBy(() -> authService.login(new LoginRequest("khach@vinafly.vn", "AnyPass@123")))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    @DisplayName("changePassword: chặn đổi mật khẩu với tài khoản Google chưa thiết lập mật khẩu local")
    void changePassword_taiKhoanGoogleChuaCoMatKhau_nemBusinessException() {
        User googleOnly = activeCustomer(88L);
        googleOnly.setPasswordHash(null);
        googleOnly.setAuthProvider("GOOGLE");

        when(userRepository.findById(88L)).thenReturn(Optional.of(googleOnly));

        assertThatThrownBy(() -> authService.changePassword(88L, new ChangePasswordRequest("old", "NewPass@123")))
                .isInstanceOf(BusinessException.class);
    }

    private Role customerRole() {
        Permission perm = new Permission();
        perm.setPermissionKey("BOOKING_READ_SELF");

        Role role = new Role();
        role.setName("CUSTOMER");
        role.setIsActive(true);
        role.setPermissions(Set.of(perm));
        return role;
    }

    private User activeCustomer(Long id) {
        Role role = customerRole();

        User u = new User();
        u.setId(id);
        u.setEmail("khach@vinafly.vn");
        u.setFullName("Nguyễn Minh Anh");
        u.getRoles().add(role);
        u.setIsActive(true);
        u.setIsDeleted(false);
        return u;
    }
}
