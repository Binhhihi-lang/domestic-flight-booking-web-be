package com.example.domesticflightbookingwebbackend.api;

import com.example.domesticflightbookingwebbackend.config.CustomAccessDeniedHandler;
import com.example.domesticflightbookingwebbackend.config.CustomJwtDecoder;
import com.example.domesticflightbookingwebbackend.config.JwtAuthenticationEntryPoint;
import com.example.domesticflightbookingwebbackend.config.SecurityConfig;
import com.example.domesticflightbookingwebbackend.controller.AuthController;
import com.example.domesticflightbookingwebbackend.dto.request.auth.LoginRequest;
import com.example.domesticflightbookingwebbackend.dto.request.auth.RegisterRequest;
import com.example.domesticflightbookingwebbackend.dto.response.auth.AuthenticatedUserResponse;
import com.example.domesticflightbookingwebbackend.dto.response.auth.LoginResponse;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.exception.GlobalExceptionHandler;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import com.example.domesticflightbookingwebbackend.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiểm thử tích hợp HTTP pipeline cho AuthController (Routing, Validation, Security, SnakeCase). */
@WebMvcTest(AuthController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
@DisplayName("AuthApiIntegration — Kiểm thử API HTTP xác thực & phân quyền")
class AuthApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    @DisplayName("POST /api/auth/register: dữ liệu hợp lệ trả HTTP 201 và JSON chuẩn snake_case")
    void register_duLieuHopLe_traVe201VaJsonSnakeCase() throws Exception {
        // Arrange
        when(authService.register(any(RegisterRequest.class))).thenReturn(sampleLoginResponse());
        String body = """
                {
                  "email": "khach@vinafly.vn",
                  "password": "Password@123",
                  "full_name": "Nguyễn Văn A",
                  "phone": "0901234567"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.access_token").value("access.jwt.token"))
                .andExpect(jsonPath("$.data.refresh_token").value("refresh.jwt.token"))
                .andExpect(jsonPath("$.data.token_type").value("Bearer"))
                .andExpect(jsonPath("$.data.user.full_name").value("Nguyễn Văn A"));
    }

    @Test
    @DisplayName("POST /api/auth/register: sai định dạng email/mật khẩu trả HTTP 400 với mã 1001")
    void register_thieuTruongVaEmailSai_traVe400Ma1001() throws Exception {
        // Arrange
        String invalidBody = """
                {
                  "email": "email-khong-hop-le",
                  "password": "123",
                  "full_name": ""
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/auth/register: email đã tồn tại trả HTTP 409 Conflict với mã 1005")
    void register_trungEmail_traVe409Ma1005() throws Exception {
        // Arrange
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new DuplicateResourceException("Email đã được sử dụng"));
        String body = """
                {
                  "email": "khach@vinafly.vn",
                  "password": "Password@123",
                  "full_name": "Nguyễn Văn A",
                  "phone": "0901234567"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1005));
    }

    @Test
    @DisplayName("POST /api/auth/login: đăng nhập thành công trả HTTP 200 và thông tin phiên")
    void login_taiKhoanHopLe_traVe200VaJsonSnakeCase() throws Exception {
        // Arrange
        when(authService.login(any(LoginRequest.class))).thenReturn(sampleLoginResponse());
        String body = """
                {
                  "email": "khach@vinafly.vn",
                  "password": "Password@123"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.access_token").value("access.jwt.token"))
                .andExpect(jsonPath("$.data.user.full_name").value("Nguyễn Văn A"));
    }

    @Test
    @DisplayName("POST /api/auth/login: sai mật khẩu trả HTTP 400 với mã lỗi 1007")
    void login_saiMatKhau_traVe400Ma1007() throws Exception {
        // Arrange
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new AppException(ErrorCode.INVALID_CREDENTIALS));
        String body = """
                {
                  "email": "khach@vinafly.vn",
                  "password": "SaiMatKhau"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1007));
    }

    @Test
    @DisplayName("POST /api/auth/logout: không đính kèm JWT token bị chặn HTTP 401 với mã 1002")
    void logout_khongCoToken_traVe401Ma1002() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @WithMockUser(authorities = "BOOKING_CREATE")
    @DisplayName("POST /api/auth/logout: thiếu quyền LOGOUT bị chặn HTTP 403 Forbidden với mã 1003")
    void logout_thieuQuyenLogout_traVe403Ma1003() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("POST /api/auth/logout: có Bearer JWT và quyền LOGOUT trả HTTP 200 và gọi service")
    void logout_duQuyenLogoutVaBearerToken_traVe200VaGoiService() throws Exception {
        // Arrange: đi qua trọn vẹn CustomJwtDecoder -> CustomJwtAuthenticationConverter -> SecurityConfig
        Jwt jwt = Jwt.withTokenValue("test.jwt.token")
                .header("alg", "HS256")
                .subject("1")
                .build();
        when(customJwtDecoder.decode("test.jwt.token")).thenReturn(jwt);
        when(userDetailsService.getAuthorities(1L))
                .thenReturn(List.of(new SimpleGrantedAuthority("LOGOUT")));

        // Act & Assert
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer test.jwt.token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        verify(authService).logout("test.jwt.token");
    }

    private LoginResponse sampleLoginResponse() {
        AuthenticatedUserResponse user = new AuthenticatedUserResponse(
                1L, "khach@vinafly.vn", "Nguyễn Văn A", "0901234567", null, "ACTIVE",
                List.of("CUSTOMER"), List.of("BOOKING_CREATE", "LOGOUT"));
        return new LoginResponse("access.jwt.token", "refresh.jwt.token", "Bearer", 900L, user);
    }
}
