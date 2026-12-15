package com.example.domesticflightbookingwebbackend.controller;

import com.example.domesticflightbookingwebbackend.common.ApiResponse;
import com.example.domesticflightbookingwebbackend.dto.request.auth.LoginRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.PasswordResetRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.RegisterRequest;
import com.example.domesticflightbookingwebbackend.dto.response.auth.AuthenticatedUserResponse;
import com.example.domesticflightbookingwebbackend.dto.response.auth.LoginResponse;
import com.example.domesticflightbookingwebbackend.dto.response.auth.PasswordResetResponse;
import com.example.domesticflightbookingwebbackend.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit test trực tiếp tầng Controller (AuthController) với AuthService mock. */
@DisplayName("AuthController — Kiểm thử trực tiếp tầng Controller xác thực")
class AuthControllerUnitTest {

    private AuthService authService;
    private AuthController controller;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        controller = new AuthController(authService);
        ReflectionTestUtils.setField(controller, "exposeResetToken", true);
    }

    @Test
    @DisplayName("register: đăng ký tài khoản hợp lệ trả về HTTP 201 Created và code 1000")
    void register_duLieuHopLe_traVe201Created() {
        // Arrange
        RegisterRequest req = new RegisterRequest("khach@vinafly.vn", "Pass@1234", "Nguyễn Văn A", "0901234567");
        LoginResponse expected = sampleLoginResponse();
        when(authService.register(req)).thenReturn(expected);

        // Act
        ResponseEntity<ApiResponse<LoginResponse>> response = controller.register(req);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(1000);
        assertThat(response.getBody().getData()).isEqualTo(expected);
        verify(authService).register(req);
    }

    @Test
    @DisplayName("login: đăng nhập hợp lệ trả về ApiResponse code 1000 kèm thông tin token")
    void login_taiKhoanHopLe_traVeCode1000VaToken() {
        // Arrange
        LoginRequest req = new LoginRequest("khach@vinafly.vn", "Pass@1234");
        LoginResponse expected = sampleLoginResponse();
        when(authService.login(req)).thenReturn(expected);

        // Act
        ApiResponse<LoginResponse> response = controller.login(req);

        // Assert
        assertThat(response.getCode()).isEqualTo(1000);
        assertThat(response.getData()).isEqualTo(expected);
        verify(authService).login(req);
    }

    @Test
    @DisplayName("logout: tách chính xác JWT sau tiền tố Bearer để truyền xuống AuthService")
    void logout_headerBearerHopLe_tachDungToken() {
        // Act
        ApiResponse<Void> response = controller.logout("Bearer abc.def.ghi");

        // Assert
        assertThat(response.getCode()).isEqualTo(1000);
        verify(authService).logout("abc.def.ghi");
    }

    @Test
    @DisplayName("logout: truyền null xuống AuthService khi thiếu header hoặc sai định dạng Bearer")
    void logout_thieuHoacSaiTienToBearer_truyenNullXuongService() {
        // Act
        controller.logout(null);
        controller.logout("Basic xyz123");

        // Assert
        verify(authService, times(2)).logout(null);
    }

    @Test
    @DisplayName("requestPasswordReset: ẩn hoặc hiện reset_token theo cờ exposeResetToken nhưng giữ nguyên thông báo trung tính")
    void requestPasswordReset_theoCauHinhExpose_anHoacHienResetToken() {
        // Arrange
        PasswordResetRequest req = new PasswordResetRequest("khach@vinafly.vn");
        when(authService.requestPasswordReset(req)).thenReturn("reset-token-999");

        // Act 1: expose = true (dev/demo)
        ReflectionTestUtils.setField(controller, "exposeResetToken", true);
        ApiResponse<PasswordResetResponse> exposed = controller.requestPasswordReset(req);

        // Act 2: expose = false (production)
        ReflectionTestUtils.setField(controller, "exposeResetToken", false);
        ApiResponse<PasswordResetResponse> hidden = controller.requestPasswordReset(req);

        // Assert
        assertThat(exposed.getData().resetToken()).isEqualTo("reset-token-999");
        assertThat(hidden.getData().resetToken()).isNull();
        assertThat(hidden.getMessage()).isEqualTo("Nếu email tồn tại, hướng dẫn đã được gửi");
    }

    private LoginResponse sampleLoginResponse() {
        AuthenticatedUserResponse user = new AuthenticatedUserResponse(
                1L, "khach@vinafly.vn", "Nguyễn Văn A", "0901234567", null, "ACTIVE",
                List.of("CUSTOMER"), List.of("BOOKING_CREATE"));
        return new LoginResponse("access.jwt", "refresh.jwt", "Bearer", 900L, user);
    }
}
